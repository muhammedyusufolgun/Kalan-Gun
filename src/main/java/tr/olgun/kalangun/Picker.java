package tr.olgun.kalangun;

import android.Manifest;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.CalendarContract;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Picker extends Activity {
    static final int PERMISSION=32;
    int widget; String target="", resizing="";
    LinearLayout page; boolean configuring;
    CalendarEvent pending;
    String editing="";
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable redraw=new Runnable(){public void run(){show();timer.postDelayed(this,60000);}};
    int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    SharedPreferences idx(){return Counter.index(this);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        Intent i=getIntent(); widget=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,0);
        if(!Counter.owns(this,widget)) widget=0;
        configuring=AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(i.getAction());
        if(state!=null){rangeKey=state.getString("rangeKey","");target=state.getString("target","");resizing=state.getString("size",""); editing=state.getString("editing","");
            if(state.containsKey("draftTitle")){
                pending=new CalendarEvent();
                pending.title=state.getString("draftTitle"); pending.time=state.getLong("draftTime");
                pending.eventId=state.getLong("draftEvent",-1);pending.calendarId=state.getLong("draftCalendar",-1);pending.all=state.getBoolean("draftAll");
            }
        }
        if(idx().contains("latestGroup")){
            SharedPreferences.Editor migration=idx().edit().remove("latestGroup");
            for(String name:idx().getAll().keySet())if(name.startsWith("group_")||name.startsWith("boardWidget_"))migration.remove(name);
            migration.apply();
        }
        setResult(RESULT_CANCELED);
        ScrollView scroll=new ScrollView(this); page=new LinearLayout(this); page.setOrientation(1);
        page.setGravity(Gravity.START); scroll.addView(page); scroll.setBackgroundColor(0xfff3f6fa);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xfff3f6fa);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView signature=new TextView(this);
        signature.setText("Muhammed Yusuf OLGUN");
        signature.setTextSize(14);signature.setTextColor(0xff666666);
        signature.setGravity(Gravity.CENTER);
        signature.setPadding(0,dp(4),0,4*signature.getLineHeight());
        root.addView(signature,new LinearLayout.LayoutParams(-1,-2));
        root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(dp(12)+in.getSystemWindowInsetLeft(),dp(10)+in.getSystemWindowInsetTop(),dp(12)+in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in;});
        setContentView(root);
        for(int id:Counter.widgets(this)) Counter.linked(this,id);
        show();
        if(state!=null) return;
        if(HeaderMenu.RANGE.equals(i.getAction())){range("");return;}
        if(HeaderMenu.CALENDAR.equals(i.getAction())){calendar("");return;}
        String selected=i.getStringExtra("counterKey");
        if(selected!=null && idx().contains("item_"+selected)){editing=selected;calendar(selected);return;}
        if(Intent.ACTION_SEND.equals(i.getAction())){
            try {
                CalendarEvent e=CalendarEvent.shared(this,i);
                accept(e);
            } catch(Exception ex){notice("Etkinlik okunamadı. Takvimde Paylaş menüsünden iCalendar (.ics) dosyasını seçin.");}
        }else if(widget==0 && Intent.ACTION_MAIN.equals(i.getAction())) calendar("");
        else if(widget!=0){
            String existing=Counter.linked(this,widget);
            if(existing.isEmpty()) calendar(""); else if(!configuring){editing=existing;calendar(existing);}
        }
    }
    void calendar(String key){
        target=key; pending=null; show();
        if(checkSelfPermission(Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR},PERMISSION);
            return;
        }
        if(getFragmentManager().findFragmentByTag("days")==null)
            {
                Bundle args=new Bundle();
                SharedPreferences e=Counter.event(this,key);
                if(e.contains("begin")){args.putLong("day",Counter.day(e).toEpochDay());args.putLong("calendar",e.getLong("calendar",-1));}
                ThirtyDays days=new ThirtyDays();days.setArguments(args);days.show(getFragmentManager(),"days");
            }
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==RANGE_PERMISSION){
            if(results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED)range(rangeKey);
            else notice("Tüm-Aralık için takvim okuma izni gerekiyor.");
            return;
        }
        if(code!=PERMISSION)return;
        if(results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED)calendar(target);
        else new AlertDialog.Builder(this).setMessage("30 günlük görünüm için takvim okuma izni gerekiyor.")
            .setNegativeButton("Kapat",null).setPositiveButton("Ayarlar",(d,w)->startActivity(new Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).show();
    }
    void accept(CalendarEvent event){
        pending=event;
        show();
    }
    void addSelected(){
        if(pending==null)return;
        CalendarEvent event=pending;
        pending=null;
        String key=Counter.save(this,target,event);
        Counter.refresh(this);
        target="";resizing="";editing="";
        if(widget!=0)Counter.bind(this,widget,key);
        if(configuring){finishConfiguration();return;}
        show();
    }
    void finishConfiguration(){
        setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widget));finish();
    }
    Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.BLACK);
        int tint="Takvim".equals(s)?0xffadede6:"Sil".equals(s)?0xffffb9b9:0xffffefb1;
        if("Tüm-Aralık".equals(s))tint=HeaderMenu.GREEN;
        if("Ana Ekrana Ekle".equals(s))tint=HeaderMenu.BLUE;
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(tint));b.setOnClickListener(v->action.run());return b;}
    List<String> keys(){
        ArrayList<String> list=new ArrayList<>();
        for(String key:idx().getAll().keySet()) if(key.startsWith("item_"))list.add(key.substring(5));
        list.sort(Comparator.comparingLong(k->Counter.event(this,k).getLong("begin",0)));return list;
    }
    void show(){
        page.removeAllViews();
        Button calendarButton=button("Kalan Gün",()->HeaderMenu.show(this,()->range(editing),()->calendar(editing)));
        calendarButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.BLACK));calendarButton.setTextColor(Color.WHITE); calendarButton.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        page.addView(calendarButton);
        if(pending!=null){
            TextView title=new TextView(this); title.setText(pending.title);title.setTextSize(17);
            title.setTextColor(Color.BLACK);page.addView(title);
            Button add=button(target.isEmpty()?"Ekle":"Kaydet",this::addSelected);add.setTextColor(Color.BLACK);
            add.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            page.addView(add);
        }
        for(String key:keys()) addCard(key);
    }
    void addCard(String key){
        SharedPreferences e=Counter.event(this,key);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        page.addView(row,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER);
        row.addView(card);
        FrameLayout frame=new FrameLayout(this);
        int initial=clamp(e.getInt("size",148)); card.addView(frame,new LinearLayout.LayoutParams(dp(initial),dp(initial)));
        ImageView image=new ImageView(this);image.setImageBitmap(Counter.image(e));frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
        String title=e.getString("title","Etkinlik");image.setContentDescription(title);
        TextView caption=new TextView(this);caption.setText(title);caption.setGravity(Gravity.CENTER);
        caption.setTextColor(0xff14263d);caption.setTextSize(16);card.addView(caption,new LinearLayout.LayoutParams(dp(initial),-2));card.setPadding(0,dp(8),0,dp(8));
        View.OnLongClickListener hold=v->{editing=key;resizing=key;show();return true;};
        for(View v:new View[]{image,caption}){
            v.setOnLongClickListener(hold); v.setOnClickListener(w->{
                if(configuring){Counter.bind(this,widget,key);finishConfiguration();}
                else{editing=key.equals(editing)?"":key;resizing="";show();}
            });
        }
        if(!editing.equals(key))return;
        LinearLayout actions=new LinearLayout(this);actions.setPadding(dp(6),0,0,0);actions.setOrientation(1);
        row.addView(actions,new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(button("Tüm-Aralık",()->range(key)));
        actions.addView(button("Takvim",()->calendar(key)));
            actions.addView(button("Sayı Rengi",()->palette(key,"number","Sayı Rengi")));
            actions.addView(button("Arkaplan Rengi",()->palette(key,"back","Arkaplan Rengi")));
            actions.addView(button("Çember Rengi",()->palette(key,"ring","Çember Rengi")));
            actions.addView(button("Boyutlandır",()->{resizing=resizing.equals(key)?"":key;show();}));
            actions.addView(button("Sil",()->delete(key,false)));
        actions.addView(button("Ana Ekrana Ekle",()->{
            if(configuring){Counter.bind(this,widget,key);finishConfiguration();}else pin(key);
        }));
        if(resizing.equals(key)) for(int x:new int[]{-1,1})for(int y:new int[]{-1,1}) corner(frame,e,x,y);
    }
    int clamp(int size){
        int max=Math.min(360,Math.round((getResources().getDisplayMetrics().widthPixels-dp(150))/getResources().getDisplayMetrics().density));
        return Math.max(68,Math.min(max,size));
    }
    void corner(FrameLayout f,SharedPreferences e,int x,int y){
        TextView grip=new TextView(this);grip.setGravity(Gravity.CENTER);grip.setTextColor(0xff075c91);
        grip.setTextSize(21);grip.setText(x==y?"⤡":"⤢");grip.setContentDescription("Boyutlandır");
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(36),dp(36),(x<0?Gravity.LEFT:Gravity.RIGHT)|(y<0?Gravity.TOP:Gravity.BOTTOM));
        f.addView(grip,lp);
        grip.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy;int base,size;
            public boolean onTouch(View v,android.view.MotionEvent m){
                switch(m.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        f.getParent().requestDisallowInterceptTouchEvent(true);
                        sx=m.getRawX();sy=m.getRawY();base=Math.round(f.getWidth()/getResources().getDisplayMetrics().density);size=base;return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=x*(m.getRawX()-sx),dy=y*(m.getRawY()-sy);
                        size=clamp(base+Math.round((Math.abs(dx)>Math.abs(dy)?dx:dy)/getResources().getDisplayMetrics().density));
                        ViewGroup.LayoutParams params=f.getLayoutParams();params.width=params.height=dp(size);f.setLayoutParams(params);return true;
                    case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                        e.edit().putInt("size",size).apply(); f.getParent().requestDisallowInterceptTouchEvent(false);return true;
                    default:return false;
                }
            }
        });
    }
    static final String[] labels={"Beyaz","Siyah","Lacivert","Mavi","Turkuaz","Yeşil","Sarı","Turuncu","Kırmızı","Mor","Gri"};
    static final int[] values={-1,Color.BLACK,0xff14263d,0xff2474da,0xff38d3ff,0xff229955,0xffffce28,0xffff8728,0xffe22938,0xff8946ce,0xff778492};
    void palette(String key,String prop,String name){
        new AlertDialog.Builder(this).setTitle(name).setItems(labels,(d,n)->{
            Counter.setColor(this,key,prop,values[n]);Counter.refresh(this);show();
        }).show();
    }
    void delete(String key,boolean confirmed){
        new AlertDialog.Builder(this).setTitle(confirmed?"Silmeyi onayla":"Etkinliği sil")
            .setMessage(confirmed?"Kalan Gün sayfasındaki bu sayaç silinsin mi?":Counter.event(this,key).getString("title","Etkinlik")+" silinsin mi?")
            .setNegativeButton("Vazgeç",null).setPositiveButton(confirmed?"Sil":"Devam",(d,w)->{
                if(confirmed){Counter.remove(this,key);editing="";target="";pending=null;resizing="";show();}else delete(key,true);
            }).show();
    }
    private static final int RANGE_PERMISSION=33;
    boolean pinInFlight;
    String rangeKey="";
    final SharedPreferences.OnSharedPreferenceChangeListener pinsChanged=(prefs,name)->{
        if(name!=null && name.startsWith("widget_")){
            pinInFlight=false;
            timer.post(()->{if(!isFinishing()&&!isDestroyed()&&hasWindowFocus())nextPin();});
        }
    };
    void range(String key){
        rangeKey=key;
        if(checkSelfPermission(Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR},RANGE_PERMISSION);return;
        }
        if(!pinQueue().isEmpty()){
            new AlertDialog.Builder(this).setTitle("Tüm-Aralık")
                .setPositiveButton("Eklemeye devam et",(d,w)->{pinInFlight=false;nextPin();})
                .setNegativeButton("Yeni aralık seç",(d,w)->{saveQueue(Collections.emptyList());selectRange(key);}).show();
        }else selectRange(key);
    }
    void selectRange(String key){
        new EventRange(this,key.isEmpty()?java.time.LocalDate.now():Counter.day(Counter.event(this,key))).show();
    }
    void importEvents(List<CalendarEvent> events,int back,int ring,int number,boolean compact){
        if(events.isEmpty()){notice("Bu aralıkta etkinlik bulunamadı.");return;}
        Map<String,String> known=new HashMap<>();
        for(String key:keys()){
            SharedPreferences e=Counter.event(this,key);
            if(e.getLong("event",-1)>=0)known.put(e.getLong("calendar",-1)+"/"+e.getLong("event",-1)+"/"+e.getLong("begin",0),key);
        }
        LinkedHashSet<String> members=new LinkedHashSet<>();
        idx().edit().putInt("back",back).putInt("ring",ring).putInt("number",number).apply();
        for(CalendarEvent e:events){
            String occurrence=e.calendarId+"/"+e.eventId+"/"+e.time;
            String key=known.get(occurrence);
            if(key==null){key=Counter.save(this,"",e);known.put(occurrence,key);}
            Counter.event(this,key).edit().putInt("back",back).putInt("ring",ring).putInt("number",number).apply();
            members.add(key);
        }
        List<String> sorted=new ArrayList<>(members);
        sorted.sort(Comparator.comparingLong((String k)->Counter.day(Counter.event(this,k)).toEpochDay())
            .thenComparingLong(k->Counter.event(this,k).getLong("begin",0)));
        saveQueue(sorted);
        idx().edit().putBoolean("compactPins",compact).apply();
        pinInFlight=false;
        Counter.refresh(this);
        show();
        nextPin();
    }
    List<String> pinQueue(){
        String saved=idx().getString("rangePins","");
        return saved.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(saved.split(",")));
    }
    void saveQueue(Collection<String> keys){idx().edit().putString("rangePins",android.text.TextUtils.join(",",keys)).apply();}
    void nextPin(){
        List<String> queue=pinQueue();
        if(queue.isEmpty())return;
        Set<String> bound=new HashSet<>();
        for(int id:Counter.widgets(this))bound.add(Counter.linked(this,id));
        queue.removeIf(key->bound.contains(key)||!Counter.event(this,key).contains("begin"));
        saveQueue(queue);show();
        if(queue.isEmpty()||pinInFlight)return;
        pinInFlight=true;
        pin(queue.get(0),idx().getBoolean("compactPins",true));
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus && page!=null){
            List<String> queue=pinQueue();
            if(!queue.isEmpty() && idx().contains("compactPins")){
                String first=queue.get(0);
                for(int id:Counter.widgets(this))if(first.equals(Counter.linked(this,id))){pinInFlight=false;nextPin();break;}
            }
        }
    }
    void pin(String key){pin(key,false);}
    void pin(String key,boolean compact){
        if(!AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported()){
            notice("Ana ekrana basılı tutup Widget’lar → Kalan Gün seçin ve etkinliğe dokunun.");return;
        }
        Intent i=new Intent(this,Counter.class).setAction(Counter.PIN).setData(Uri.parse("kalangun://pin/"+UUID.randomUUID())).putExtra("key",key);
        int flags=PendingIntent.FLAG_ONE_SHOT;
        if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
        PendingIntent callback=PendingIntent.getBroadcast(this,0,i,flags);
        if(!AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this,compact?CompactCounter.class:Counter.class),null,callback)){
            callback.cancel();notice("Ana ekranın Widget’lar menüsünden ekleyin.");
        }
    }
    @Override protected void onResume(){super.onResume();idx().registerOnSharedPreferenceChangeListener(pinsChanged);redraw.run();}
    @Override protected void onPause(){idx().unregisterOnSharedPreferenceChangeListener(pinsChanged);timer.removeCallbacks(redraw);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("rangeKey",rangeKey);b.putString("target",target);b.putString("size",resizing);b.putString("editing",editing);
        if(pending!=null){b.putLong("draftCalendar",pending.calendarId);b.putLong("draftEvent",pending.eventId);b.putString("draftTitle",pending.title);b.putLong("draftTime",pending.time);b.putBoolean("draftAll",pending.all);}
    }
}
