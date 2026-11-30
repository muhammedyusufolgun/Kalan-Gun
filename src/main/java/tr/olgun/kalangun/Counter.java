package tr.olgun.kalangun;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.time.*;
import java.util.*;

public class Counter extends AppWidgetProvider {
    static final String PIN = "tr.olgun.kalangun.PIN_EVENT";
    static final int NUMBER = Color.BLACK, BACK = Color.WHITE, RING = 0xffe22938;
    static SharedPreferences index(Context c) { return c.getSharedPreferences("page", 0); }
    static SharedPreferences event(Context c,String key) { return c.getSharedPreferences("item_"+key,0); }
    static int[] widgets(Context c) { AppWidgetManager m=AppWidgetManager.getInstance(c);
        int[] normal=m.getAppWidgetIds(new ComponentName(c,Counter.class));
        int[] small=m.getAppWidgetIds(new ComponentName(c,CompactCounter.class));
        int[] all=Arrays.copyOf(normal,normal.length+small.length);
        System.arraycopy(small,0,all,normal.length,small.length);return all; }
    static boolean owns(Context c,int id) {
        for(int i : widgets(c)) if(i==id) return true;
        return false;
    }
    static String linked(Context c,int id) {
        String ref=index(c).getString("widget_"+id,"");
        SharedPreferences old=c.getSharedPreferences("countdown_"+id,0);
        if(ref.isEmpty() && old.contains("begin")) {
            ref="legacy-"+id;
            event(c,ref).edit().putString("title",old.getString("title","Etkinlik"))
                .putLong("begin",old.getLong("begin",0)).putBoolean("all",old.getBoolean("all",false))
                .putLong("start",old.getLong("start",LocalDate.now().toEpochDay())).apply();
            index(c).edit().putString("widget_"+id,ref).putBoolean("item_"+ref,true).apply();
            c.deleteSharedPreferences("countdown_"+id);
        }
        return ref;
    }
    static String save(Context c,String key,CalendarEvent value) {
        boolean creating=key.isEmpty();
        if(creating) key=UUID.randomUUID().toString();
        SharedPreferences.Editor item=event(c,key).edit();
        if(creating && index(c).contains("number")) copyColors(index(c),item);
        item.putLong("calendar",value.calendarId).putLong("event",value.eventId)
            .putString("title",value.title).putLong("begin",value.time).putBoolean("all",value.all)
            .putLong("start",LocalDate.now().toEpochDay()).apply();
        index(c).edit().putBoolean("item_"+key,true).apply();
        return key;
    }
    static void copyColors(SharedPreferences source,SharedPreferences.Editor dest){
        dest.putInt("back",source.getInt("back",BACK)).putInt("ring",source.getInt("ring",RING))
            .putInt("number",source.getInt("number",NUMBER));
    }
    static void setColor(Context c,String key,String prop,int value){
        SharedPreferences e=event(c,key);
        e.edit().putInt(prop,value).apply();
        SharedPreferences.Editor defaults=index(c).edit();
        copyColors(e,defaults);defaults.apply();
    }
    static void bind(Context c,int id,String key) {
        if(!owns(c,id) || !event(c,key).contains("begin")) return;
        index(c).edit().putString("widget_"+id,key).remove("removed_"+id).apply(); draw(c,id);
    }
    static void remove(Context c,String key) {
        for(int id:widgets(c)) if(linked(c,id).equals(key)) index(c).edit().remove("widget_"+id).putBoolean("removed_"+id,true).apply();
        c.deleteSharedPreferences("item_"+key);
        index(c).edit().remove("item_"+key).apply(); refresh(c);
    }
    static LocalDate day(SharedPreferences e) {
        return Instant.ofEpochMilli(e.getLong("begin",0)).atZone(e.getBoolean("all",false)?ZoneOffset.UTC:ZoneId.systemDefault()).toLocalDate();
    }
    static long remainingDays(LocalDate target,LocalDate today) {
        return target.toEpochDay()-today.toEpochDay();
    }
    static Bitmap image(SharedPreferences e) {
        Bitmap b=Bitmap.createBitmap(360,360,Bitmap.Config.ARGB_8888);
        paintFace(new Canvas(b),e);
        return b;
    }
    static void paintFace(Canvas canvas,SharedPreferences e){
        boolean ready=e.contains("begin");
        LocalDate current=LocalDate.now(), target=day(e);
        long today=current.toEpochDay(), end=target.toEpochDay(), left=remainingDays(target,current);
        boolean done=ready && (e.getBoolean("all",false)?today>=end:System.currentTimeMillis()>=e.getLong("begin",0));
        int ring=e.getInt("ring",done?0xffff3030:RING);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(e.getInt("back",done?0xffbc141e:BACK)); canvas.drawCircle(180,180,177,p);
        RectF bounds=new RectF(12,12,348,348);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(15); p.setColor(ring); p.setAlpha(55); canvas.drawOval(bounds,p);
        p.setAlpha(255); p.setStrokeCap(Paint.Cap.ROUND);
        long span=Math.max(1,end-e.getLong("start",today));
        float fraction=done?1:Math.min(1f,(float)left/span);
        canvas.drawArc(bounds,-90,360*fraction,false,p);
        String value=ready?Long.toString(left):"+";
        p.setStyle(Paint.Style.FILL); p.setColor(e.getInt("number",done?Color.WHITE:NUMBER));
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(142);
        if(p.measureText(value)>255) p.setTextSize(142*255/p.measureText(value));
        canvas.drawText(value,180,180-(p.ascent()+p.descent())/2,p);
    }
    static void draw(Context c,int id) {
        String key=linked(c,id);
        if(index(c).getBoolean("removed_"+id,false)){
            RemoteViews cleared=new RemoteViews(c.getPackageName(),R.layout.removed_widget);
            AppWidgetManager.getInstance(c).updateAppWidget(id,cleared);
            return;
        }
        SharedPreferences e=event(c,key);
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
        v.setImageViewBitmap(R.id.ring,image(e));
        String title=e.getString("title","Etkinlik seç");
        v.setTextViewText(R.id.caption,title);
        v.setContentDescription(R.id.ring,title+(e.contains("begin")?", "+remainingDays(day(e),LocalDate.now())+" gün":""));
        Intent open=new Intent(c,Picker.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        v.setOnClickPendingIntent(R.id.panel,PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        AppWidgetManager.getInstance(c).updateAppWidget(id,v);
    }
    static void refresh(Context c) { for(int id:widgets(c)) draw(c,id); }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){ for(int id:ids) draw(c,id); }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){ draw(c,id); }
    @Override public void onDeleted(Context c,int[] ids){ for(int id:ids){index(c).edit().remove("widget_"+id).remove("removed_"+id).apply(); c.deleteSharedPreferences("countdown_"+id);} }
    @Override public void onReceive(Context c,Intent i){
        super.onReceive(c,i);
        if(PIN.equals(i.getAction())) bind(c,i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,0),i.getStringExtra("key"));
        else if(Intent.ACTION_DATE_CHANGED.equals(i.getAction())||Intent.ACTION_TIME_CHANGED.equals(i.getAction())||Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) refresh(c);
    }
}
