package tr.olgun.kalangun;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Instances;
import android.widget.Button;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class EventRange {
    final LocalDate[] dates;
    final Picker picker;
    final DateTimeFormatter format=DateTimeFormatter.ofPattern("dd.MM.yyyy");
    EventRange(Picker picker,LocalDate initial){
        this.picker=picker;
        dates=new LocalDate[]{initial,initial};
    }
    Button dateButton(int index,String label){
        Button button=new Button(picker);
        Runnable refresh=()->button.setText(label+"  "+format.format(dates[index]));
        refresh.run();
        button.setOnClickListener(v->{
            LocalDate day=dates[index];
            new DatePickerDialog(picker,(view,y,m,d)->{
                dates[index]=LocalDate.of(y,m+1,d);
                refresh.run();
            },day.getYear(),day.getMonthValue()-1,day.getDayOfMonth()).show();
        });
        return button;
    }
    void show(){
        LinearLayout fields=new LinearLayout(picker);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.addView(dateButton(0,"Başlangıç"));fields.addView(dateButton(1,"Bitiş"));
        AlertDialog dialog=new AlertDialog.Builder(picker).setTitle("Tüm-Aralık").setView(fields)
            .setPositiveButton("Onayla",null).setNegativeButton("Vazgeç",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{
            if(dates[1].isBefore(dates[0])){picker.notice("Bitiş tarihi başlangıçtan önce olamaz.");return;}
            dialog.dismiss();
            load(null);
        }));
        dialog.show();
    }
    void load(ActiveCalendar chosen){
        Context app=picker.getApplicationContext();
        new Thread(()->{
            try{
                List<ActiveCalendar> options=ActiveCalendar.available(app);
                ActiveCalendar cal=chosen==null?ActiveCalendar.selected(app,options):chosen;
                if(cal==null){
                    picker.runOnUiThread(()->{
                        if(picker.isFinishing()||picker.isDestroyed())return;
                        if(options.isEmpty()){picker.notice("Etkin takvim bulunamadı.");return;}
                        String[] labels=new String[options.size()];
                        for(int i=0;i<labels.length;i++)labels[i]=options.get(i).label();
                        new AlertDialog.Builder(picker).setTitle("Varsayılan takvimi seç").setItems(labels,(dlg,i)->{
                            ActiveCalendar a=options.get(i);a.remember(app);load(a);
                        }).show();
                    });
                    return;
                }
                List<CalendarEvent> events=read(app,cal,dates[0],dates[1]);
                picker.runOnUiThread(()->{if(!picker.isDestroyed()&&!picker.isFinishing())picker.importEvents(events);});
            }catch(RuntimeException ex){picker.runOnUiThread(()->{if(!picker.isDestroyed())picker.notice("Takvim okunamadı.");});}
        }).start();
    }
    static List<CalendarEvent> read(Context c,ActiveCalendar cal,LocalDate first,LocalDate last){
        List<CalendarEvent> result=new ArrayList<>();
        ZoneId local=ZoneId.systemDefault();
        long begin=Math.min(first.atStartOfDay(local).toInstant().toEpochMilli(),first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        LocalDate after=last.plusDays(1);
        long end=Math.max(after.atStartOfDay(local).toInstant().toEpochMilli(),after.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        Uri.Builder uri=Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(uri,begin); ContentUris.appendId(uri,end);
        try(Cursor rows=c.getContentResolver().query(uri.build(),new String[]{Instances.EVENT_ID,Instances.TITLE,Instances.BEGIN,Instances.END,Instances.ALL_DAY},
            Instances.CALENDAR_ID+"=?",new String[]{Long.toString(cal.id)},Instances.BEGIN+" ASC, "+Instances.EVENT_ID+" ASC")){
            if(rows==null)throw new IllegalStateException();
            while(rows.moveToNext()){
                CalendarEvent e=new CalendarEvent();
                e.calendarId=cal.id;e.eventId=rows.getLong(0);
                String title=rows.getString(1);
                if(title!=null&&!title.isEmpty())e.title=title;
                e.time=rows.getLong(2);e.all=rows.getInt(4)!=0;
                ZoneId zone=e.all?ZoneOffset.UTC:local;
                long startBound=first.atStartOfDay(zone).toInstant().toEpochMilli();
                long endBound=after.atStartOfDay(zone).toInstant().toEpochMilli();
                if(e.time<endBound && (rows.getLong(3)>startBound||e.time>=startBound))result.add(e);
            }
        }
        return result;
    }
}