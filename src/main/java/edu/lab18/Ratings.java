package edu.lab18;

import java.util.*;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Ratings {
    private final Players players;
    private final Matches matches;
    Ratings(Players players, Matches matches){this.players=players;this.matches=matches;}

    void finish(String id,List<Accounts.User> users,long winner,String tape) {
        var m=new FinishedMatch();
        m.id=id;
        m.finishedAt=Instant.now();
        m.names=String.join(",",users.stream().map(Accounts.User::name).toList());
        m.participants=String.join(",",users.stream().map(u->Long.toString(u.id())).toList());
        m.winner=winner;
        m.tape=tape;
        matches.save(m);
    }

    private List<Accounts.User> roster(FinishedMatch m){
        String[] names=m.names.split(","), ids=m.participants.split(",");
        var result=new ArrayList<Accounts.User>();
        for(int i=0;i<ids.length;i++) result.add(new Accounts.User(Long.parseLong(ids[i]),names[i]));
        return result;
    }

    private boolean played(FinishedMatch m,long id){
        return Arrays.asList(m.participants.split(",")).contains(String.valueOf(id));
    }

    private Stats stats(Player p,List<FinishedMatch> games){
        int wins=0,draws=0,losses=0;
        for(var m:games) if(played(m,p.id)){
            if(m.winner==0) draws++;
            else if(m.winner==p.id) wins++;
            else losses++;
        }
        return new Stats(p.id,p.name,3*wins+draws,wins,draws,losses);
    }

    Stats stats(long id){
        return stats(players.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)),matches.findAll());
    }

    List<Stats> leaderboard(){
        var games=matches.findAll();
        return players.findAll().stream().map(p->stats(p,games))
            .sorted(Comparator.comparingInt(Stats::points).reversed().thenComparing(Stats::name)).limit(50).toList();
    }

    List<MatchView> history(long id){
        return matches.findAll().stream().filter(m->played(m,id))
            .sorted(Comparator.comparing((FinishedMatch m)->m.finishedAt).reversed())
            .map(m->new MatchView(m.id,roster(m),m.winner,m.finishedAt,"")).toList();
    }

    MatchView replay(long userId,String id){
        var m=matches.findById(id).filter(v->played(v,userId))
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new MatchView(m.id,roster(m),m.winner,m.finishedAt,m.tape);
    }

    record Stats(long id,String name,int points,int wins,int draws,int losses){}
    record MatchView(String id,List<Accounts.User> players,long winner,Instant finishedAt,String tape){}
}
