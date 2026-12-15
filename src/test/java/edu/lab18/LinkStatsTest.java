package edu.lab18;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LinkStatsTest {
    @Test void delayedPongsCannotReplaceNewerMeasurements() {
        var stats=new LinkStats();
        assertEquals(1,stats.start(0));
        assertEquals(0,stats.start(2000));
        assertEquals(2,stats.start(6000));
        stats.pong("1",6001);
        assertEquals(-1,stats.ping(6001));
        stats.pong("2",6074);
        assertEquals(74,stats.ping(6100));
        assertEquals(-1,stats.ping(11000));
    }

    @Test void peakIncludesCurrentStallAndExpires() {
        var stats=new LinkStats();
        stats.frame(true,100);
        stats.frame(true,150);
        assertEquals(50,stats.peak(160));
        assertEquals(450,stats.peak(600));
        for(int t=600;t<=5650;t+=50)stats.frame(true,t);
        assertEquals(50,stats.peak(5650));
        stats.frame(false,5700);
        assertEquals(-1,stats.peak(5800));
    }

    @Test void authenticatedPingWorksInLobbyAndMatch() throws Exception {
        var accounts=mock(Accounts.class);
        when(accounts.user("test")).thenReturn(new Accounts.User(1,"pilot"));
        var json=new ObjectMapper();
        var sessions=new GameSessions(accounts,null,json);
        var channel=new EmbeddedChannel();
        sessions.onMessage(channel,"{\"type\":\"auth\",\"token\":\"test\"}");
        assertNotNull(channel.readOutbound());
        for(int i=1;i<=2;i++){
            if(i==2)sessions.onMessage(channel,"{\"type\":\"train\",\"value\":2}");
            sessions.onMessage(channel,"{\"type\":\"ping\",\"value\":"+i+"}");
            String raw=channel.readOutbound();
            assertEquals(GameProtocol.Event.notice("pong",""+i),json.readValue(raw,GameProtocol.Event.class));
        }
        channel.finishAndReleaseAll();
    }
}
