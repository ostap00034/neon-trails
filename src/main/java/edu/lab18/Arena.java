package edu.lab18;

import java.util.*;
import static edu.lab18.GameProtocol.*;

/** A step is simultaneous. All collisions are resolved before any trail is extended. */
final class Arena {
    static final int W=64,H=40;
    static final int[] DX={1,0,-1,0}, DY={0,1,0,-1};
    private static final int[][] START={{9,19,0},{54,20,2},{31,5,1},{32,34,3},
        {9,6,0},{54,33,2},{9,33,0},{54,6,2}};
    final char[] board = new char[W*H];
    final List<Rider> riders = new ArrayList<>();
    final StringBuilder tape = new StringBuilder();
    private final int[] pending = new int[8];

    Arena(List<Accounts.User> users) {
        Arrays.fill(board,'.');
        for (var user:users) {
            int i=riders.size();
            int[] p=START[i];
            riders.add(new Rider(user.id(),user.name(),p[0],p[1],p[2],true));
            pending[i]=p[2];
            board[p[1]*W+p[0]]=(char)('0'+i);
        }
    }

    void turn(int i,int d) {
        if(d>=0 && d<4 && d!=(riders.get(i).dir()+2)%4) pending[i]=d;
    }

    private int destination(Rider r,int d) {
        int x=r.x()+DX[d], y=r.y()+DY[d];
        return x<0 || x>=W || y<0 || y>=H ? -1 : y*W+x;
    }

    void bot(int i) {
        Rider r=riders.get(i);
        int best=-1;
        for(int d=0;d<4;d++) {
            int pos=destination(r,d);
            if(pos<0 || board[pos]!='.' || d==(r.dir()+2)%4) continue;
            int score=(d==r.dir()?3:0)+java.util.concurrent.ThreadLocalRandom.current().nextInt(3);
            int x=pos%W,y=pos/W;
            for(int j=0;j<10 && x>=0 && x<W && y>=0 && y<H && board[y*W+x]=='.';j++) {
                score++; x+=DX[d]; y+=DY[d];
            }
            if(score>best){best=score;pending[i]=d;}
        }
    }

    void step(Set<Long> forfeits) {
        int[] next=new int[riders.size()];
        int[] hits=new int[board.length];
        for(int i=0;i<next.length;i++){
            Rider r=riders.get(i);
            next[i]=r.alive() && !forfeits.contains(r.id()) ? destination(r,pending[i]) : -1;
            if(next[i]>=0) hits[next[i]]++;
        }
        for(int i=0;i<next.length;i++){
            int p=next[i];
            int action=p<0 || hits[p]>1 || board[p]!='.' ? 4 : pending[i];
            apply(i,action);
            tape.append((char)('0'+action));
        }
    }

    void apply(int i,int action) {
        Rider r=riders.get(i);
        if(action==4) {
            riders.set(i,new Rider(r.id(),r.name(),r.x(),r.y(),r.dir(),false));
        } else {
            int p=destination(r,action);
            board[p]=(char)('0'+i);
            riders.set(i,new Rider(r.id(),r.name(),p%W,p/W,action,true));
        }
    }

    int survivors(){return (int)riders.stream().filter(Rider::alive).count();}
    long winner(){return riders.stream().filter(Rider::alive).mapToLong(Rider::id).findFirst().orElse(0);}
}
