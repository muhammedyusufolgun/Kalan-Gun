package tr.olgun.kalangun;

import android.content.*;
import android.graphics.*;
import android.text.*;
import java.util.*;

final class GroupGrid {
    final List<String> keys=new ArrayList<>();
    final Context context;
    final int columns,rows,width,height;

    GroupGrid(Context c,String group,int w,int h){
        context=c;width=Math.max(1,w);height=Math.max(1,h);
        for(String key:Counter.index(c).getStringSet("group_"+group,Collections.emptySet()))
            if(Counter.event(c,key).contains("begin"))keys.add(key);
        keys.sort(Comparator.comparingLong((String k)->Counter.day(Counter.event(c,k)).toEpochDay())
            .thenComparingLong(k->Counter.event(c,k).getLong("begin",0)).thenComparing(k->k));
        columns=columns(keys.size(),width,height);
        rows=Math.max(1,(keys.size()+columns-1)/columns);
    }
    static int columns(int count,int w,int h){
        int best=1;double largest=0;
        for(int n=1;n<=count;n++){
            int rows=1+(count-1)/n;
            double size=Math.min((double)w/n,(double)h/rows*.8);
            if(size>largest){largest=size;best=n;}
        }
        return best;
    }
    String at(float x,float y){
        if(x<0||y<0||x>=width||y>=height)return null;
        int index=(int)(y*rows/height)*columns+(int)(x*columns/width);
        return index<keys.size()?keys.get(index):null;
    }
    void draw(Canvas canvas){
        canvas.drawColor(0xfff3f6fa);
        float w=(float)width/columns,h=(float)height/rows;
        float face=Math.min(w*.94f,h*.77f);
        TextPaint label=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        label.setTextAlign(Paint.Align.CENTER);label.setColor(0xff14263d);
        label.setTextSize(Math.min(face*.19f,h*.17f));
        for(int i=0;i<keys.size();i++){
            SharedPreferences event=Counter.event(context,keys.get(i));
            float cx=(i%columns+.5f)*w,top=(i/columns+.5f)*h-(face+label.getTextSize()*1.3f)/2;
            canvas.save();
            canvas.translate(cx-face/2,top);canvas.scale(face/360,face/360);
            Counter.paintFace(canvas,event);canvas.restore();
            String title=TextUtils.ellipsize(event.getString("title","Etkinlik"),label,w*.94f,TextUtils.TruncateAt.END).toString();
            canvas.drawText(title,cx,top+face-label.ascent(),label);
        }
    }
}
