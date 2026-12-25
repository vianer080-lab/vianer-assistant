package com.vianerapps.trial;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;

final class Brain {
    static final String HASH="ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a";
    static final String URL_MODEL="https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf";
    static native byte[] generate(String path, byte[] tokens);
    static native void cancel();
    static final boolean supported;
    static {
        boolean ok=false;
        try {System.loadLibrary("liya");ok=true;} catch(UnsatisfiedLinkError ignored){}
        supported=ok;
    }
    static void install(File target,Consumer<String> progress) throws Exception {
        File tmp=new File(target.getPath()+".part");
        MessageDigest dig=MessageDigest.getInstance("SHA-256");
        URL url=new URL(URL_MODEL);
        for(int redirects=0;redirects<7;redirects++){
            if(!"https".equals(url.getProtocol())) throw new IOException();
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(18000);c.setReadTimeout(40000);
            try{
                int code=c.getResponseCode();
                if(code>=300&&code<400){url=new URL(url,c.getHeaderField("Location"));continue;}
                if(code!=200)throw new IOException();
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(tmp)){
                    byte[] data=new byte[131072];int n;long done=0,last=-1;
                    while((n=in.read(data))!=-1){
                        done+=n;
                        if(Thread.currentThread().isInterrupted()||done>410000000)throw new IOException();
                        out.write(data,0,n);dig.update(data,0,n);
                        if(done/1000000!=last){last=done/1000000;progress.accept("Загружено "+last+" из 397 МБ");}
                    }
                }
                StringBuilder hex=new StringBuilder();
                for(byte b:dig.digest())hex.append(String.format(Locale.US,"%02x",b&255));
                if(!HASH.equals(hex.toString())||!tmp.renameTo(target))throw new IOException();
                return;
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    static String clean(String s){return s.replace("<|","").replace("|>","").replaceAll("[\\p{Cntrl}]+"," ").trim();}
    static String answer(File model,String text,String history) {
        String prompt="<|im_start|>system\nТы Лия, виртуальная собеседница. Говори по-русски, от женского лица. Отвечай коротко и естественно. Не выдумывай факты. Не обещай выполнять действия вне комнаты. /no_think<|im_end|>\n"+history+"<|im_start|>user\n"+clean(text)+" /no_think<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n";
        byte[] out=generate(model.getPath(),prompt.getBytes(StandardCharsets.UTF_8));
        if(out==null)return "";
        return new String(out,StandardCharsets.UTF_8).replaceAll("(?s)<think>.*?(</think>|$)","").trim();
    }
}
