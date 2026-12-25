package com.vianerapps.trial;
import org.godotengine.godot.GodotActivity;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import android.app.AlertDialog;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

public final class RoomActivity extends GodotActivity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService work=Executors.newSingleThreadExecutor();
    private final AtomicReference<String> input=new AtomicReference<>("");
    private final Deque<String> history=new ArrayDeque<>();
    private volatile String state="Разговор выключен",caption="Скажи «Лия, помой полы» или напиши вопрос.",download="";
    private volatile boolean session,downloading;
    private boolean foreground,ready,waitingPermission,thinking,speaking;
    private int gen,errors;
    private TextToSpeech tts;
    private SpeechRecognizer mic;
    private final Runnable tryBargeIn=this::listenForInterrupt;
    private void listenForInterrupt(){
        if(!foreground||!session||!speaking||mic!=null||Build.VERSION.SDK_INT<31)return;
        try{
            if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(this))return;
            final SpeechRecognizer current=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            mic=current;
            current.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){
                    if(mic==current)state="Микрофон включён · «Лия, подожди»";
                }
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float f){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){}
                public void onEvent(int i,Bundle b){}
                public void onError(int code){
                    if(mic!=current)return;
                    closeMic();
                    state="Говорю · кнопка «Перебить»";
                    if(code==6||code==7)ui.postDelayed(tryBargeIn,550);
                }
                public void onResults(Bundle b){check(b,true);}
                public void onPartialResults(Bundle b){check(b,false);}
                private void check(Bundle b,boolean last){
                    if(mic!=current||!speaking)return;
                    ArrayList<String> items=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(items!=null&&!items.isEmpty()&&items.get(0)!=null){
                        String q=items.get(0).toLowerCase(Locale.ROOT).replaceAll("[.,!?]","").trim();
                        if(q.matches(".*лия +(подожди|стоп|постой)( .*|$)")&&!caption.toLowerCase(Locale.ROOT).replaceAll("[.,!?]","").contains("лия подожди")){
                            interruptNow();state="Остановилась";ui.postDelayed(retry,200);return;
                        }
                    }
                    if(last){closeMic();state="Говорю · кнопка «Перебить»";ui.postDelayed(tryBargeIn,400);}
                }
            });
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            current.startListening(i);
        }catch(RuntimeException e){closeMic();}
    }
    private File model;
    private final Runnable retry=this::listen;
    @Override public void onCreate(Bundle saved){
        model=new File(getFilesDir(),"qwen3.gguf");
        super.onCreate(saved);
        tts=new TextToSpeech(this,code->ui.post(()->{
            if(tts==null)return;
            ready=code==TextToSpeech.SUCCESS&&tts.setLanguage(Locale.forLanguageTag("ru-RU"))>=0;
            if(!ready)caption="Для озвучки включи русский синтез речи в Android.";
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){}
                public void onDone(String id){ui.post(()->spoken(id));}
                public void onError(String id){ui.post(()->spoken(id));}
            });
        }));
    }
    public String readPhrase(){return input.getAndSet("");}
    public String voiceState(){return state;}
    public String subtitle(){return caption;}
    public String modelState(){return !Brain.supported?"Нужен Android 64 бит":model.isFile()?"Модель готова":downloading?download:"Скачать модель · 397 МБ";}
    public boolean talking(){return session;}
    public void downloadModel(){runOnUiThread(()->{
        if(!Brain.supported||downloading||model.isFile())return;
        new AlertDialog.Builder(this).setTitle("Разговор на телефоне").setMessage("Скачать Qwen3 0.6B с Hugging Face? Около 397 МБ. Лучше по Wi-Fi. Оставь приложение открытым до завершения.").setNegativeButton("Позже",null).setPositiveButton("Скачать",(d,w)->{
            if(getFilesDir().getUsableSpace()<500000000){caption="Освободи хотя бы 500 МБ.";return;}
            downloading=true;download="Подключение…";
            work.execute(()->{
                try{Brain.install(model,s->download=s);caption="Модель готова. Задай вопрос.";}
                catch(Exception e){new File(model.getPath()+".part").delete();caption="Не удалось загрузить модель. Проверь сеть и повтори.";}
                finally{downloading=false;}
            });
        }).show();
    });}
    public void startTalk(){runOnUiThread(()->{
        if(session||!foreground)return;
        if(!SpeechRecognizer.isRecognitionAvailable(this)){caption="Распознавание Android недоступно. Можно печатать.";return;}
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            waitingPermission=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},441);return;
        }
        interruptNow();session=true;errors=0;listen();
    });}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=441||!waitingPermission)return;
        if(results.length==0||results[0]!=PackageManager.PERMISSION_GRANTED){waitingPermission=false;caption="Нет разрешения на микрофон. Доступен текст.";}
        else ui.post(this::afterGrant);
    }
    private void afterGrant(){
        if(foreground&&waitingPermission&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){waitingPermission=false;startTalk();}
    }
    public void stopTalk(){runOnUiThread(()->end("Разговор завершён"));}
    public void interruptTalk(){runOnUiThread(()->{interruptNow();if(session)listen();else state="Разговор выключен";});}
    private void interruptNow(){
        gen++;ui.removeCallbacks(tryBargeIn);ui.removeCallbacks(retry);input.set("");closeMic();
        if(tts!=null)tts.stop();
        if(thinking&&Brain.supported)Brain.cancel();
        speaking=false;thinking=false;
    }
    private void end(String message){
        session=false;waitingPermission=false;interruptNow();history.clear();state="Микрофон выключен";caption=message;
    }
    private void closeMic(){SpeechRecognizer old=mic;mic=null;if(old!=null){old.cancel();old.destroy();}}
    private void listen(){
        if(!session||!foreground||speaking||thinking||mic!=null)return;
        try{
            final SpeechRecognizer current=SpeechRecognizer.createSpeechRecognizer(this);
            mic=current;state="Включаю микрофон…";
            current.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){if(mic==current)state="Слушаю…";}
                public void onBeginningOfSpeech(){if(mic==current)state="Слушаю тебя…";}
                public void onRmsChanged(float f){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){if(mic==current)state="Распознаю…";}
                public void onPartialResults(Bundle b){}
                public void onEvent(int i,Bundle b){}
                public void onError(int code){
                    if(mic!=current)return;
                    closeMic();
                    if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS||code==12||code==13){end("Проверь разрешение и русский язык распознавания Android.");return;}
                    if(code!=6&&code!=7&&++errors>=3){end("Нет связи с распознаванием Android. Можно печатать.");return;}
                    state="Пауза микрофона";ui.postDelayed(retry,code==6||code==7?420:1500);
                }
                public void onResults(Bundle b){
                    if(mic!=current)return;
                    closeMic();errors=0;
                    ArrayList<String> words=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(words==null||words.isEmpty()||words.get(0).trim().isEmpty()){ui.postDelayed(retry,350);return;}
                    state="Микрофон на паузе";input.set(words.get(0).trim());
                }
            });
            Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
            current.startListening(intent);
        }catch(RuntimeException e){end("Распознавание недоступно. Напиши вопрос.");}
    }
    public void respond(String phrase,String local){runOnUiThread(()->{
        if(!foreground||phrase.isEmpty())return;
        interruptNow();
        String q=phrase.trim().toLowerCase(Locale.ROOT).replaceAll("[.,!?]","").replaceFirst("^лия +","");
        if(q.matches("заверши разговор|закончи разговор|выключи микрофон|конец разговора")){end("До встречи!");return;}
        if(!local.isEmpty()){say(local);return;}
        if(q.equals("привет")||q.equals("ты меня слышишь")){say("Слышу тебя. О чём поговорим?");return;}
        if(!Brain.supported||!model.isFile()){say("Для свободного разговора нужна модель. Пока могу помыть пол.");return;}
        String question=phrase.substring(0,Math.min(phrase.length(),420));
        String context=String.join("",history);
        int turn=gen;thinking=true;state="Думаю · микрофон выключен";caption="Ты: "+question;
        work.execute(()->{
            String answer;
            try{answer=Brain.answer(model,question,context);}catch(Exception|LinkageError e){answer="";}
            String reply=answer;
            ui.post(()->{
                if(turn!=gen||!foreground)return;
                thinking=false;
                if(reply.isEmpty()){say("Не получилось сформировать ответ. Попробуй короче.");return;}
                history.addLast("<|im_start|>user\n"+Brain.clean(question)+"<|im_end|>\n<|im_start|>assistant\n"+Brain.clean(reply)+"<|im_end|>\n");
                while(history.size()>3)history.removeFirst();
                say(reply);
            });
        });
    });}
    private void say(String text){
        caption="Лия: "+text;
        if(!session){state="Ответ текстом";return;}
        speaking=true;state="Говорю · можно перебить";
        String id=String.valueOf(gen);
        if(!ready||tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,id)==TextToSpeech.ERROR)spoken(id);
        else {ui.postDelayed(tryBargeIn,350);ui.postDelayed(()->{if(speaking&&id.equals(String.valueOf(gen))){tts.stop();spoken(id);}},65000);}
    }
    private void spoken(String id){
        if(!speaking||!id.equals(String.valueOf(gen)))return;
        ui.removeCallbacks(tryBargeIn);closeMic();speaking=false;state="Пауза микрофона";if(session)ui.postDelayed(retry,400);
    }
    @Override public void onResume(){super.onResume();foreground=true;ui.post(this::afterGrant);}
    @Override public void onPause(){foreground=false;if(session||thinking||speaking)end("Разговор остановлен.");super.onPause();}
    @Override public void onDestroy(){end("");ui.removeCallbacksAndMessages(null);work.shutdownNow();if(tts!=null){tts.shutdown();tts=null;}super.onDestroy();}
}
