package edu.lab18;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javafx.application.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import static edu.lab18.GameProtocol.*;

public class GameClient {
    public static void main(String[] args){Application.launch(Window.class,args);}

    public static class Window extends Application {
        final BorderPane root=new BorderPane();
        final Label status=label("","hint");
        final Label latency=label("","hint");
        long nextProbe, apiMs=-1;
        boolean probing;
        final Label identity=label("","hint");
        GameHttpClient api;
        Accounts.Login login;
        GameClientConnection connection;
        String host;
        int port;
        int revision;
        boolean playing;
        boolean soundOn=true;
        NeonBoard board;
        VBox roster;
        Label clock;
        Button finish;
        Timeline replayTimer;
        final ExecutorService worker=Executors.newSingleThreadExecutor(r->{var t=new Thread(r);t.setDaemon(true);return t;});

        static Label label(String s,String style){
            Label l=new Label(s);l.getStyleClass().add(style);return l;
        }
        static Button button(String text,Runnable run){
            Button b=new Button(text);b.setOnAction(e->run.run());return b;
        }
        static Button primary(String text,Runnable run){
            Button b=button(text,run);b.getStyleClass().add("primary");return b;
        }
        static VBox box(double spacing,Node... nodes){
            var v=new VBox(spacing,nodes);v.setAlignment(Pos.CENTER_LEFT);return v;
        }
        static HBox row(Node... nodes){
            HBox h=new HBox(12,nodes);h.setAlignment(Pos.CENTER_LEFT);return h;
        }
        static Region spacer(){var r=new Region();HBox.setHgrow(r,Priority.ALWAYS);return r;}
        static VBox panel(Node...nodes){
            var v=box(16,nodes);v.getStyleClass().add("panel");v.setMaxHeight(Region.USE_PREF_SIZE);return v;
        }
        void page(Node n){
            if(replayTimer!=null)replayTimer.stop();
            revision++;root.setCenter(n);
        }
        <T> void request(Callable<T> fn,Consumer<T> success){
            int id=revision;
            worker.submit(()->{
                try{
                    T value=fn.call();
                    Platform.runLater(()->{if(id==revision)success.accept(value);});
                }catch(Exception e){
                    Platform.runLater(()->{if(id==revision)status.setText("Ошибка · "+Objects.toString(e.getMessage(),"Сервер недоступен"));});
                }
            });
        }

        public void start(Stage stage){
            var args=getParameters().getRaw();
            host=Transport.clientHost(args.toArray(new String[0]));
            port=7118;
            api=new GameHttpClient(Transport.api(host));
            root.setPadding(new Insets(22,28,18,28));
            var sound=new ToggleButton("Звук");
            sound.setSelected(true);
            sound.setOnAction(e->{soundOn=sound.isSelected();sound.setText(soundOn?"Звук":"Без звука");});
            var head=row(label("NEON","logo"),label("TRAILS","brand"),spacer(),latency,identity,sound);
            head.setPadding(new Insets(0,0,18,0));
            root.setTop(head);root.setBottom(status);
            BorderPane.setMargin(status,new Insets(15,0,0,0));
            // Scale the complete arena and controls together on low-resolution screens.
            var bounds=javafx.stage.Screen.getPrimary().getVisualBounds();
            double scale=Math.min(1,Math.min(bounds.getWidth()/1100,(bounds.getHeight()-50)/700));
            root.setMinSize(1100,700);
            root.setPrefSize(1100,700);
            root.setMaxSize(1100,700);
            root.getStyleClass().add("neon-root");
            var view=new StackPane(root);
            view.setStyle("-fx-background-color:#081127");
            var scene=new Scene(view,1100*scale,700*scale);
            var zoom=javafx.beans.binding.Bindings.min(scene.widthProperty().divide(1100),scene.heightProperty().divide(700));
            root.scaleXProperty().bind(zoom);
            root.scaleYProperty().bind(zoom);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/neon.css")).toExternalForm());
            scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED,e->{
                if(!playing)return;
                int dir=switch(e.getCode()){
                    case D,RIGHT->0;case S,DOWN->1;case A,LEFT->2;case W,UP->3;default->-1;
                };
                if(dir>=0){send("turn",dir);e.consume();}
            });
            stage.setScene(scene);stage.setTitle("Neon Trails • Lab 18");
            stage.setMinWidth(640);stage.setMinHeight(440);
            latency.setTooltip(new Tooltip("Пинг — ответ игрового сервера. API — резервный замер по HTTPS.\nПауза — самый большой интервал между кадрами за 5 секунд. Обычно около 50 мс."));
            var monitor=new Timeline(new KeyFrame(Duration.millis(250), e->showLatency()));
            monitor.setCycleCount(Animation.INDEFINITE);
            monitor.play();
            auth();stage.show();
        }
        public void stop(){login=null;if(connection!=null)connection.close();worker.shutdownNow();}

        void auth(){
            playing=false;identity.setText("");login=null;latency.setText("");
            status.setText("SPRING  /  "+host+":8118     NETTY  /  "+host+":"+port);
            TextField name=new TextField();name.setPromptText("Логин");
            PasswordField pass=new PasswordField();pass.setPromptText("Пароль");
            Consumer<Boolean> submit=register->{
                String n=name.getText().trim(),p=pass.getText();
                if(!n.matches("[a-zA-Z0-9_]{3,20}")||p.length()<8||p.length()>24){
                    status.setText("Логин: 3–20 латинских букв, цифр или _. Пароль: 8–24 символа.");return;
                }
                status.setText("Подключаемся…");
                request(()->api.authenticate(register,n,p),l->{
                    login=l;identity.setText(l.user().name());page(label("Подключение к арене…","title"));connect();
                });
            };
            var enter=primary("Войти",()->submit.accept(false));enter.setDefaultButton(true);
            var form=panel(label("Профиль пилота","title"),name,pass,
                row(enter,button("Регистрация",()->submit.accept(true))),
                label("Логин от 3 знаков  /  Пароль от 8 знаков","hint"));
            form.setPrefWidth(390);
            var left=box(18,label("АРКАДА    /    02 — 08 ИГРОКОВ","accent"),
                label("Оставь след.\nОстанься в игре.","hero"),preview());
            var wrap=row(left,spacer(),form);wrap.setMaxWidth(975);page(wrap);
        }

        NeonBoard preview(){
            var b=new NeonBoard(6);
            Arena a=new Arena(List.of(new Accounts.User(1,""),new Accounts.User(2,"")));
            for(int i=0;i<33;i++){
                if(i==6){a.turn(0,3);a.turn(1,1);}
                if(i==16){a.turn(0,0);a.turn(1,2);}
                if(i==30){a.turn(0,1);a.turn(1,3);}
                a.step(Set.of());
            }
            b.draw(new Event("state","",1,new String(a.board),a.riders,0),0);return b;
        }

        void showLatency(){
            var link=connection;
            if(login==null || link==null || nextProbe==Long.MAX_VALUE)return;
            long now=GameClientConnection.now();
            long ping=link.stats.ping(now), gap=link.stats.peak(now);
            if(ping<0 && !probing && now>=nextProbe){
                probing=true;
                nextProbe=now+5000;
                api.apiPing().thenAccept(ms->Platform.runLater(()->{
                    if(link==connection){apiMs=ms;probing=false;}
                }));
            }
            boolean fallback=ping<0;
            if(fallback)ping=apiMs;
            String text=ping<0?"Пинг —":(fallback?"Пинг API ":"Пинг ")+ping+" мс";
            if(gap>=0)text+="   ·   Пауза "+gap+" мс";
            String color=gap>=250 || ping>=180?"#ff577d":gap>=130 || ping>=90?"#ffdf54":ping<0?"#9caeca":"#68ff93";
            latency.setText(text);
            latency.setStyle("-fx-text-fill: "+color+";");
        }

        void connect(){
            var current=login;
            nextProbe=GameClientConnection.now()+3000;
            apiMs=-1;
            probing=false;
            latency.setText("Пинг —");
            // Only consecutive state frames may replace one another. Keep control events ordered.
            var frames=new Consumer<Event>(){
                java.util.concurrent.atomic.AtomicReference<Event> slot;
                public void accept(Event e){
                    if(!"state".equals(e.type())){
                        slot=null;
                        Platform.runLater(()->{if(current==login)event(e);});
                        return;
                    }
                    if(slot==null)slot=new java.util.concurrent.atomic.AtomicReference<>();
                    var pending=slot;
                    if(pending.getAndSet(e)!=null)return;
                    Platform.runLater(()->{
                        var frame=pending.getAndSet(null);
                        if(current==login)event(frame);
                    });
                }
            };
            connection=new GameClientConnection(host,port,current.token(),api.json,frames,
                ()->Platform.runLater(()->{
                    if(login!=current)return;
                    nextProbe=Long.MAX_VALUE;
                    latency.setText("Нет связи");
                    status.setText("Связь прервана · пробуем подключиться снова…");
                    var timer=new PauseTransition(Duration.seconds(1));
                    timer.setOnFinished(ev->{if(login==current)connect();});timer.play();
                }));
            connection.open();
        }
        void send(String type,int value){connection.send(new Command(type,null,value));}
        void event(Event e){
            status.setText("●  NETTY ONLINE     /     "+e.message());
            switch(e.type()){
                case "denied"->{auth();status.setText(e.message());}
                case "lobby"->lobby();
                case "queue"->page(panel(label("Подбор игроков","title"),label(e.message(),"hero"),button("Отмена",()->send("cancel",0))));
                default->game(e);
            }
        }

        void lobby(){
            playing=false;
            var count=new ComboBox<Integer>();count.getItems().addAll(2,3,4,5,6,7,8);count.setValue(2);
            var profile=label("Загрузка статистики…","body");
            var left=panel(label("БЫСТРЫЙ МАТЧ","accent"),label("Неоновая арена","hero"),
                label("Избегай стен и любых следов. Побеждает последний пилот.","body"),
                row(label("Игроков на арене","hint"),count),
                row(primary("Найти матч",()->send("join",count.getValue())),
                    button("С ботами",()->send("train",count.getValue()))),
                label("Управление   W A S D   или   ← ↑ ↓ →","hint"));
            var right=panel(label(login.user().name(),"title"),profile,
                row(button("Рейтинг",this::leaders),button("История",this::history)),
                button("Выйти",()->{auth();connection.close();}));
            right.setPrefWidth(335);
            var wrap=row(left,right);wrap.setAlignment(Pos.CENTER);page(wrap);
            String token=login.token();
            request(()->api.me(token),s->profile.setText("Рейтинг   "+s.points()+"\n\nПобеды   "+s.wins()+"     Ничьи   "+s.draws()+"\nПоражения   "+s.losses()));
        }

        void game(Event e){
            if(!playing){
                playing=true;board=new NeonBoard(11);
                roster=box(9);clock=label("","title");
                finish=button("Сдаться",()->{send("leave",0);finish.setDisable(true);});
                var side=panel(clock,roster,finish);side.setPrefWidth(215);
                var wrap=row(board,side);wrap.setAlignment(Pos.CENTER);page(wrap);
            }
            board.draw(e,login.user().id());
            if(soundOn && e.tick()<=0 && e.tick()%20==0 && !e.type().equals("pause"))Tone.play(e.tick()==0?880:440);
            clock.setText(String.format("%02d:%02d",Math.max(0,e.tick()/1200),Math.max(0,e.tick()/20%60)));
            int i=0;
            for(var r:e.riders()){
                if(roster.getChildren().size()<=i)roster.getChildren().add(label("","pilot"));
                Label name=(Label)roster.getChildren().get(i);
                name.setText((r.alive()?"●  ":"×  ")+r.name()+(r.id()==login.user().id()?"  ‹":""));
                name.setStyle("-fx-text-fill: #"+NeonBoard.palette[i++].toString().substring(2,8)+";");name.setOpacity(r.alive()?1:.5);
                if(!r.alive()&&r.id()==login.user().id()){
                    finish.setText("Наблюдение");finish.setDisable(true);
                }
            }
            if(e.type().equals("end")){
                if(soundOn){
                    if(e.winner()==login.user().id())Tone.play(523,659,784,1047);
                    else Tone.play(392,294,196);
                }
                var pulse=new javafx.animation.FadeTransition(Duration.millis(350),board);
                pulse.setFromValue(.65);pulse.setToValue(1);pulse.setAutoReverse(true);pulse.setCycleCount(3);pulse.play();
                playing=false;finish.setText("В лобби");finish.setDisable(false);finish.setOnAction(ev->lobby());
            }
        }

        VBox list(String title){
            VBox rows=box(10);
            ScrollPane scroll=new ScrollPane(rows);scroll.setFitToWidth(true);scroll.setPrefHeight(390);
            var content=panel(row(label(title,"title"),spacer(),button("В лобби",this::lobby)),scroll);
            content.setMaxWidth(850);page(content);return rows;
        }
        void leaders(){
            var rows=list("Рейтинг пилотов");
            String token=login.token();
            request(()->api.leaderboard(token),stats->{
                int rank=1;
                for(var s:stats)rows.getChildren().add(row(label("#"+rank++,"accent"),label(s.name(),"body"),spacer(),
                    label(s.wins()+" побед   /   "+s.draws()+" ничьих   /   "+s.losses()+" поражений","hint"),label(s.points()+" очк.","accent")));
            });
        }
        void history(){
            var rows=list("История матчей");
            String token=login.token();
            request(()->api.history(token),games->{
                if(games.isEmpty())rows.getChildren().add(label("Здесь появятся завершённые сетевые матчи.","body"));
                for(var m:games){
                    var line=row(label(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm").withZone(java.time.ZoneId.systemDefault()).format(m.finishedAt()),"hint"),
                        label(m.players().size()+" игроков","body"),spacer(),
                        label(m.winner()==0?"Ничья":m.winner()==login.user().id()?"Победа":"Поражение","accent"));
                    line.getChildren().add(button("▶  Повтор",()->request(()->api.replay(token,m.id()),this::replay)));
                    rows.getChildren().add(line);
                }
            });
        }

        void replay(Ratings.MatchView m){
            var b=new NeonBoard(11);
            int size=m.players().size(),last=m.tape().length()/size;
            var slider=new Slider(0,last,0);slider.setPrefWidth(704);
            var frame=label("","accent");
            var play=button("▶  Старт",()->{});
            var controls=row(button("История",this::history),button("−1",()->slider.decrement()),play,
                button("+1",()->slider.increment()),spacer(),frame);
            slider.setBlockIncrement(1);
            var wrap=box(14,b,slider,controls);wrap.setMaxWidth(704);page(wrap);
            Runnable render=()->{
                int step=(int)slider.getValue();
                Arena a=new Arena(m.players());
                for(int j=0;j<step*size;j++)a.apply(j%size,m.tape().charAt(j)-'0');
                b.draw(new Event(step==last?"end":"state","",step*2,new String(a.board),a.riders,m.winner()),login.user().id());
                frame.setText("КАДР   "+step+" / "+last);
                if(step==last){replayTimer.stop();play.setText("▶  Старт");}
            };
            replayTimer=new Timeline(new KeyFrame(Duration.millis(100),e->slider.increment()));
            replayTimer.setCycleCount(Animation.INDEFINITE);
            slider.valueProperty().addListener((o,old,v)->render.run());
            play.setOnAction(e->{
                if(replayTimer.getStatus()==Animation.Status.RUNNING){replayTimer.pause();play.setText("▶  Старт");}
                else{if(slider.getValue()>=last)slider.setValue(0);replayTimer.play();play.setText("Ⅱ  Пауза");}
            });
            render.run();
        }
    }
}
