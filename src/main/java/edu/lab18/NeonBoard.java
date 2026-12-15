package edu.lab18;

import javafx.scene.canvas.*;
import javafx.scene.paint.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.text.*;
import static edu.lab18.GameProtocol.*;

class NeonBoard extends Canvas {
    static final Color[] palette={c("#41f9ff"),c("#ff477f"),c("#c68cff"),c("#ffdf54"),
        c("#68ff93"),c("#ff8748"),c("#6596ff"),c("#ff88fb")};
    private static Color c(String hex){return Color.web(hex);}
    private final double cell;
    NeonBoard(int size){super(size*Arena.W,size*Arena.H);cell=size;}
    private final GraphicsContext g=getGraphicsContext2D();

    void draw(Event e,long self){
        double w=getWidth(), h=getHeight();
        g.setFill(new RadialGradient(0,0,.5,.5,.74,true,CycleMethod.NO_CYCLE,
            new Stop(0,c("#142448")),new Stop(1,c("#070c20"))));
        g.fillRect(0,0,w,h);
        g.setLineWidth(1);
        for(int i=1;i<Arena.W;i++){
            g.setStroke(c(i%8==0?"#23355b":"#1a2a49"));
            g.strokeLine(i*cell+.5,0,i*cell+.5,h);
            if(i<Arena.H)g.strokeLine(0,i*cell+.5,w,i*cell+.5);
        }
        g.setStroke(c("#4f6899"));g.strokeRect(.5,.5,w-1,h-1);
        for(int i=0;i<e.board().length();i++){
            int k=e.board().charAt(i)-'0';
            if(k<0)continue;
            double x=(i%Arena.W)*cell,y=(i/Arena.W)*cell;
            Color color=palette[k];
            g.setFill(color.deriveColor(0,1,1,.10));
            g.fillRoundRect(x-cell*.65,y-cell*.65,cell*2.3,cell*2.3,cell,cell);
            g.setFill(color.deriveColor(0,1,1,.85));
            g.fillRoundRect(x+.6,y+.6,cell-1,cell-1,3,3);
            g.setFill(Color.rgb(255,255,255,.52));
            g.fillOval(x+cell*.33,y+cell*.33,cell*.34,cell*.34);
        }
        int i=0;
        for(var r:e.riders()){
            Color color=palette[i++];
            double x=(r.x()+.5)*cell,y=(r.y()+.5)*cell;
            g.save();g.translate(x,y);
            g.setEffect(new DropShadow(14,color));
            if(r.alive()){
                g.rotate(r.dir()*90);
                g.setFill(color);
                g.fillPolygon(new double[]{cell,-cell*.8,-cell*.4,-cell*.8},new double[]{0,-cell*.76,0,cell*.76},4);
                g.setFill(Color.WHITE);g.fillOval(-3,-3,6,6);
            }else{
                g.setLineWidth(2);g.setStroke(color);
                for(int j=0;j<9;j++){g.rotate(40);g.strokeLine(6,0,10+j%3*4,0);}
            }
            g.restore();
            if(e.tick()<0 && cell>=10){
                g.setTextAlign(TextAlignment.CENTER);
                g.setFont(Font.font("System",FontWeight.BOLD,13));
                g.setFill(color);
                g.fillText(r.name()+(r.id()==self?"  • ВЫ":""),x,y-18,150);
            }
        }
        String banner=switch(e.type()){
            case "pause"->e.message();
            case "end"->e.message().equals("Тренировка") && !e.riders().get(0).alive()?"ВЫБЫЛИ":e.winner()==0?"НИЧЬЯ":e.winner()==self?"ПОБЕДА":"ПОБЕДИТЕЛЬ  /  "+e.riders().stream().filter(Rider::alive).findFirst().orElseThrow().name();
            default->e.tick()<0?String.valueOf((-e.tick()+19)/20):"";
        };
        if(!banner.isEmpty()){
            g.setFill(Color.rgb(5,9,24,.88));
            g.fillRoundRect(w/2- Math.min(205,w*.48),h/2-39,Math.min(410,w*.96),78,22,22);
            g.setFill(Color.WHITE);g.setTextAlign(TextAlignment.CENTER);
            g.setFont(Font.font("System",FontWeight.EXTRA_BOLD,banner.length()==1?46:22));
            g.fillText(banner,w/2,h/2+9,w*.84);
        }
    }
}
