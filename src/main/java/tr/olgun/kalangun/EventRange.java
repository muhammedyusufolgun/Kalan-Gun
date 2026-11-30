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
    final java.time.LocalTime[] times={java.time.LocalTime.MIN,java.time.LocalTime.of(23,59)};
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
    Button timeButton(int index){
        Button button=new Button(picker);
        Runnable refresh=()->button.setText(times[index].format(DateTimeFormatter.ofPattern("HH:mm")));
        refresh.run();
        button.setOnClickListener(v->new android.app.TimePickerDialog(picker,(view,h,m)->{
            times[index]=java.time.LocalTime.of(h,m);refresh.run();
        },times[index].getHour(),times[index].getMinute(),true).show());
        return button;
    }
    void show(){
        LinearLayout fields=new LinearLayout(picker);
        fields.setOrientation(LinearLayout.VERTICAL);
        android.widget.TextView hint=new android.widget.TextView(picker);
        hint.setText("Toplu widget oluşturmadan önce ana ekranın sonuna yeni bir sayfa açınız.");
        int pad=picker.dp(12);hint.setPadding(pad,pad,pad,pad);fields.addView(hint);
        for(int i=0;i<2;i++){
            LinearLayout row=new LinearLayout(picker);fields.addView(row);
            row.addView(dateButton(i,i==0?"Başlangıç":"Bitiş"),new LinearLayout.LayoutParams(0,-2,1));
            row.addView(timeButton(i));
        }
        AlertDialog dialog=new AlertDialog.Builder(picker).setTitle("Tüm-Aralık").setView(fields)
            .setPositiveButton("Takvim seç",null).setNegativeButton("Vazgeç",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{
            if(dates[1].atTime(times[1]).isBefore(dates[0].atTime(times[0]))){picker.notice("Bitiş başlangıçtan önce olamaz.");return;}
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
                if(chosen==null){
                    picker.runOnUiThread(()->{
                        if(picker.isFinishing()||picker.isDestroyed())return;
                        if(options.isEmpty()){picker.notice("Etkin takvim bulunamadı.");return;}
                        String[] labels=new String[options.size()];
                        for(int i=0;i<labels.length;i++)labels[i]=options.get(i).label();
                        new AlertDialog.Builder(picker).setTitle("Takvim seç").setSingleChoiceItems(labels,options.indexOf(cal),(dlg,i)->{
                            dlg.dismiss();
                            ActiveCalendar a=options.get(i);a.remember(app);load(a);
                        }).show();
                    });
                    return;
                }
                List<CalendarEvent> events=read(app,cal,dates[0].atTime(times[0]),dates[1].atTime(times[1]).plusMinutes(1));
                picker.runOnUiThread(()->{if(!picker.isDestroyed()&&!picker.isFinishing())style(events);});
            }catch(RuntimeException ex){picker.runOnUiThread(()->{if(!picker.isDestroyed())picker.notice("Takvim okunamadı.");});}
        }).start();
    }
    void style(List<CalendarEvent> events){
        if(events.isEmpty()){picker.notice("Bu aralıkta etkinlik bulunamadı.");return;}
        String[] names={"Arkaplan Rengi","Çember Rengi","Sayı Rengi"};
        int[] colors={picker.idx().getInt("back",Counter.BACK),picker.idx().getInt("ring",Counter.RING),picker.idx().getInt("number",Counter.NUMBER)};
        LinearLayout panel=new LinearLayout(picker);panel.setOrientation(1);
        for(int i=0;i<names.length;i++){
            final int slot=i;
            Button b=new Button(picker);b.setAllCaps(false);panel.addView(b);
            Runnable label=()->{
                String value=String.format("#%06X",colors[slot]&0xffffff);
                for(int j=0;j<Picker.values.length;j++)if(Picker.values[j]==colors[slot])value=Picker.labels[j];
                b.setText(names[slot]+" · "+value);
            };
            label.run();
            b.setOnClickListener(v->new AlertDialog.Builder(picker).setTitle(names[slot]).setItems(Picker.labels,(d,n)->{
                colors[slot]=Picker.values[n];label.run();
            }).show());
        }
        android.widget.CheckBox compact=new android.widget.CheckBox(picker);
        compact.setText("Küçük boyut (1 × 1)");compact.setChecked(true);panel.addView(compact);
        new AlertDialog.Builder(picker).setTitle(events.size()+" sayaç").setView(panel)
            .setNegativeButton("Vazgeç",null).setPositiveButton("Ana sayfaya ekle",(d,w)->picker.importEvents(events,colors[0],colors[1],colors[2],compact.isChecked())).show();
    }
    static List<CalendarEvent> read(Context c,ActiveCalendar cal,java.time.LocalDateTime first,java.time.LocalDateTime after){
        List<CalendarEvent> result=new ArrayList<>();
        ZoneId local=ZoneId.systemDefault();
        long begin=Math.min(first.atZone(local).toInstant().toEpochMilli(),first.atZone(ZoneOffset.UTC).toInstant().toEpochMilli());
        long end=Math.max(after.atZone(local).toInstant().toEpochMilli(),after.atZone(ZoneOffset.UTC).toInstant().toEpochMilli());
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
                long startBound=first.atZone(zone).toInstant().toEpochMilli();
                long endBound=after.atZone(zone).toInstant().toEpochMilli();
                if(e.time<endBound && (rows.getLong(3)>startBound||e.time>=startBound))result.add(e);
            }
        }
        return result;
    }
}