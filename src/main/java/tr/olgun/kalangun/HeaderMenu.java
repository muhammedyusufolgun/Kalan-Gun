package tr.olgun.kalangun;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.widget.Button;
import android.widget.LinearLayout;

final class HeaderMenu {
    static final String RANGE="tr.olgun.kalangun.HEADER_RANGE";
    static final String CALENDAR="tr.olgun.kalangun.HEADER_CALENDAR";
    static final int GREEN=0xffc9efce, BLUE=0xffbde4ff;

    static void show(Activity activity,Runnable range,Runnable calendar){
        LinearLayout options=new LinearLayout(activity);
        options.setOrientation(LinearLayout.VERTICAL);
        AlertDialog dialog=new AlertDialog.Builder(activity).setView(options).create();
        add(options,dialog,"Tüm-Aralık",GREEN,range);
        add(options,dialog,"Takvim",0xffadede6,calendar);
        dialog.show();
    }

    private static void add(LinearLayout options,AlertDialog dialog,String label,int color,Runnable action){
        Button button=new Button(options.getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.BLACK);
        button.setBackgroundTintList(ColorStateList.valueOf(color));
        button.setOnClickListener(v->{dialog.dismiss();action.run();});
        options.addView(button);
    }
}
