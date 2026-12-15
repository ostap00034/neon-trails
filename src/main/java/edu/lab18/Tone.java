package edu.lab18;

import javax.sound.sampled.*;
import java.util.concurrent.*;

final class Tone {
    private static final ExecutorService audio=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"neon-tones"); t.setDaemon(true); return t;
    });
    static void play(int... notes){
        audio.execute(()->{
            var fmt=new AudioFormat(22050,16,1,true,false);
            try(SourceDataLine out=AudioSystem.getSourceDataLine(fmt)){
                out.open(fmt);out.start();
                for(int hz:notes){
                    byte[] pcm=new byte[5292];
                    for(int i=0;i<pcm.length/2;i++){
                        double envelope=Math.sin(Math.PI*i/(pcm.length/2));
                        int sample=(int)(3000*envelope*Math.sin(2*Math.PI*hz*i/22050));
                        pcm[i*2]=(byte)sample;pcm[i*2+1]=(byte)(sample>>8);
                    }
                    out.write(pcm,0,pcm.length);
                }
                out.drain();
            }catch(Exception ignored){/* Continue silently if no output device is available. */}
        });
    }
}
