package edu.lab18;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.Channel;
import org.slf4j.*;
import org.springframework.stereotype.Component;
import static edu.lab18.GameProtocol.*;

@Component
class GameSessions {
    private static final Logger log=LoggerFactory.getLogger(GameSessions.class);
    private final Accounts accounts;
    private final Ratings ratings;
    private final ObjectMapper json;
    private final Map<Channel,Accounts.User> users=new HashMap<>();
    private final Map<Long,Channel> online=new HashMap<>();
    private final Map<Integer,List<Accounts.User>> queues=new HashMap<>();
    private final Map<Long,Room> playing=new HashMap<>();
    private final List<Room> rooms=new ArrayList<>();

    GameSessions(Accounts accounts,Ratings ratings,ObjectMapper json){
        this.accounts=accounts; this.ratings=ratings; this.json=json;
    }

    private static final class Room {
        final String id=UUID.randomUUID().toString();
        final List<Accounts.User> seats;
        final Arena arena;
        final boolean practice;
        final Set<Long> forfeits=new HashSet<>();
        final Map<Long,Integer> absent=new HashMap<>();
        int tick=-60;

        Room(List<Accounts.User> seats,boolean practice){
            this.seats=List.copyOf(seats);
            this.practice=practice;
            arena=new Arena(seats);
        }
    }

    // Netty dispatches commands, disconnects and ticks on the same game loop.
    boolean isAuthenticated(Channel c){return users.containsKey(c);}

    private String encode(Event event){
        try{return json.writeValueAsString(event)+"\n";}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }

    private void send(long id,String frame){
        Channel c=online.get(id);
        if(c!=null && c.isActive() && c.isWritable()) c.writeAndFlush(frame);
    }

    void onMessage(Channel c,String raw){
        Command cmd;
        try{cmd=json.readValue(raw,Command.class);}
        catch(Exception ex){c.close();return;}
        if(cmd==null || cmd.type()==null){c.close();return;}
        var user=users.get(c);
        if(user==null){
            var u="auth".equals(cmd.type())?accounts.user(cmd.token()):null;
            if(u==null || online.containsKey(u.id())){
                c.writeAndFlush(encode(Event.notice("denied",u==null?"Сеанс истёк":"Аккаунт уже в игре")))
                    .addListener(io.netty.channel.ChannelFutureListener.CLOSE);
                return;
            }
            users.put(c,u);online.put(u.id(),c);
            log.info("Connected {}",u.name());
            if(!playing.containsKey(u.id())) send(u.id(),encode(Event.notice("lobby","")));
            return;
        }
        if ("ping".equals(cmd.type()) && cmd.value()!=null) {
            send(user.id(),encode(Event.notice("pong",cmd.value().toString())));
            return;
        }
        Room room=playing.get(user.id());
        int value=cmd.value()==null?-1:cmd.value();
        if(room!=null){
            if(cmd.type().equals("turn")) room.arena.turn(room.seats.indexOf(user),value);
            if(cmd.type().equals("leave")) room.forfeits.add(user.id());
            return;
        }
        if(cmd.type().equals("cancel")){
            unqueue(user); send(user.id(),encode(Event.notice("lobby","")));return;
        }
        if(value<2||value>8) return;
        if(cmd.type().equals("train")){
            unqueue(user);
            var seats=new ArrayList<Accounts.User>();
            seats.add(user);
            for(int i=1;i<value;i++) seats.add(new Accounts.User(-i,"CPU "+i));
            start(seats,true);
        }else if(cmd.type().equals("join")){
            unqueue(user);
            var q=queues.computeIfAbsent(value,k->new ArrayList<>());
            q.add(user);
            if(q.size()==value){start(q,false);q.clear();}
            else notifyQueue(q,value);
        }
    }

    private void start(List<Accounts.User> seats,boolean practice){
        Room room=new Room(seats,practice);
        rooms.add(room);
        for(var u:seats) if(u.id()>0)playing.put(u.id(),room);
        log.info("Start {} players={} training={}",room.id,seats.size(),practice);
    }

    private void notifyQueue(List<Accounts.User> q,int size){
        String frame=encode(Event.notice("queue",q.size()+" / "+size));
        q.forEach(u->send(u.id(),frame));
    }

    private void unqueue(Accounts.User user){
        queues.forEach((size,q)->{if(q.remove(user))notifyQueue(q,size);});
    }

    void disconnected(Channel c){
        var u=users.remove(c);
        if(u!=null){
            online.remove(u.id(),c);unqueue(u);
            log.info("Disconnected {}",u.name());
        }
    }

    record Activity(int online, int rooms) {}
    volatile Activity activity = new Activity(0,0);
    void tick(){
        if(activity.online()!=online.size() || activity.rooms()!=rooms.size())
            activity = new Activity(online.size(),rooms.size());
        for(var it=rooms.iterator();it.hasNext();){
            Room r=it.next();
            try{if(update(r))it.remove();}
            catch(Exception e){
                log.error("Match failed {}",r.id,e);
                for(var u:r.seats){
                    playing.remove(u.id());
                    send(u.id(),encode(Event.notice("lobby","Ошибка матча")));
                }
                it.remove();
            }
        }
    }

    private boolean update(Room r){
        Arena a=r.arena;
        int waiting=0;
        for(var rider:a.riders){
            long id=rider.id();
            if(!rider.alive() || id<0 || r.forfeits.contains(id))continue;
            if(online.containsKey(id)){r.absent.remove(id);continue;}
            int elapsed=r.absent.merge(id,1,Integer::sum);
            if(elapsed>=200)r.forfeits.add(id);
            else waiting=Math.max(waiting,200-elapsed);
        }
        if(waiting==0){
            r.tick++;
            if(r.tick>0 && r.tick%2==0){
                if(r.practice)for(int i=1;i<a.riders.size();i++)a.bot(i);
                a.step(r.forfeits);
            }
        }
        boolean end=a.survivors()<=1 || (r.practice && !a.riders.get(0).alive());
        long winner=end?a.winner():0;
        if(end){
            if(!r.practice)ratings.finish(r.id,r.seats,winner,a.tape.toString());
            log.info("Finish {} winner={}",r.id,winner);
        }
        String label=waiting>0?"Переподключение · "+((waiting+19)/20)+" с":r.practice?"Тренировка":"Сетевой матч";
        String frame=encode(new Event(end?"end":waiting>0?"pause":"state",label,r.tick,new String(a.board),a.riders,winner));
        for(var u:r.seats){
            if(end)playing.remove(u.id());
            send(u.id(),frame);
        }
        return end;
    }
}
