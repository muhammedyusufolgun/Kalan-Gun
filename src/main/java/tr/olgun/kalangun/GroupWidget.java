package tr.olgun.kalangun;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.util.UUID;

public class GroupWidget extends AppWidgetProvider {
    static final String PIN="tr.olgun.kalangun.PIN_GROUP";
    static ComponentName provider(Context c){return new ComponentName(c,GroupWidget.class);}
    static void pin(Activity a,String group){
        AppWidgetManager m=AppWidgetManager.getInstance(a);
        Intent callback=new Intent(a,GroupWidget.class).setAction(PIN)
            .setData(Uri.parse("kalangun://group-pin/"+UUID.randomUUID())).putExtra("group",group);
        int flags=PendingIntent.FLAG_ONE_SHOT;
        if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
        PendingIntent done=PendingIntent.getBroadcast(a,0,callback,flags);
        if(!m.isRequestPinAppWidgetSupported()||!m.requestPinAppWidget(provider(a),null,done)){
            done.cancel();
            Toast.makeText(a,"Ana ekranın widget menüsünden Kalan Gün · Tüm-Aralık bileşenini ekleyin.",Toast.LENGTH_LONG).show();
        }
    }
    static void draw(Context c,int id){
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        SharedPreferences settings=Counter.index(c);
        String binding="boardWidget_"+id;
        String group=settings.getString(binding,settings.getString("latestGroup",""));
        if(!group.isEmpty()&&!settings.contains(binding))settings.edit().putString(binding,group).apply();
        Bundle opts=m.getAppWidgetOptions(id);
        boolean portrait=c.getResources().getConfiguration().orientation!=2;
        int w=Math.max(1,opts.getInt(portrait?AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH:AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,300));
        int h=Math.max(1,opts.getInt(portrait?AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT:AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,300));
        float scale=Math.min(c.getResources().getDisplayMetrics().density,440f/Math.max(w,h));
        int width=Math.max(1,Math.round(w*scale)),height=Math.max(1,Math.round(h*scale));
        Bitmap image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        GroupGrid grid=new GroupGrid(c,group,width,height);
        grid.draw(new Canvas(image));
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.group_widget);
        v.setImageViewBitmap(R.id.group_image,image);
        v.setContentDescription(R.id.group_image,grid.keys.size()+" toplu sayaç");
        v.setOnClickPendingIntent(R.id.group_image,PendingIntent.getActivity(c,id,GroupPage.open(c,group),
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }
    static void refresh(Context c){for(int id:AppWidgetManager.getInstance(c).getAppWidgetIds(provider(c)))draw(c,id);}
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)draw(c,id);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){draw(c,id);}
    @Override public void onDeleted(Context c,int[] ids){for(int id:ids)Counter.index(c).edit().remove("boardWidget_"+id).apply();}
    @Override public void onReceive(Context c,Intent i){
        super.onReceive(c,i);
        if(PIN.equals(i.getAction())){
            int id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,0);
            String group=i.getStringExtra("group");
            if(group==null||!Counter.index(c).contains("group_"+group))return;
            for(int own:AppWidgetManager.getInstance(c).getAppWidgetIds(provider(c)))if(id==own){
                Counter.index(c).edit().putString("boardWidget_"+id,group).apply();draw(c,id);break;
            }
        }else if(Intent.ACTION_DATE_CHANGED.equals(i.getAction())||Intent.ACTION_TIME_CHANGED.equals(i.getAction())||Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction()))refresh(c);
    }
}
