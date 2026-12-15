package edu.lab18;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static edu.lab18.GameProtocol.Rider;

class ArenaTest {
    final List<Accounts.User> users=List.of(new Accounts.User(1,"alice"),new Accounts.User(2,"bob"));
    final Arena a=new Arena(users);

    @Test void cannotReverse(){
        a.turn(0,2);a.step(Set.of());
        assertEquals(10,a.riders.get(0).x());
    }
    @Test void headOnIsDraw(){
        a.riders.set(1,new Rider(2,"bob",11,19,2,true));
        a.step(Set.of());
        assertEquals(0,a.survivors());
        assertEquals(0,a.winner());
    }
    @Test void wallEliminates(){
        a.turn(0,3);
        for(int i=0;i<20;i++)a.step(Set.of());
        assertEquals(2,a.winner());
    }
    @Test void ownTrailEliminates(){
        for(int d:new int[]{0,1,2,3}){a.turn(0,d);a.step(Set.of());}
        assertFalse(a.riders.get(0).alive());
    }
    @Test void opponentTrailEliminates(){
        a.riders.set(0,new Rider(1,"alice",53,20,0,true));
        a.step(Set.of());
        assertFalse(a.riders.get(0).alive());
    }
    @Test void forfeit(){
        a.step(Set.of(2L));assertEquals(1,a.winner());
    }
    @Test void replayMatchesServer(){
        for(int d:new int[]{1,0,3,2}){a.turn(0,d);a.step(Set.of());}
        Arena copy=new Arena(users);
        for(int j=0;j<a.tape.length();j++)copy.apply(j%2,a.tape.charAt(j)-'0');
        assertArrayEquals(a.board,copy.board);
        assertEquals(a.riders,copy.riders);
    }
}
