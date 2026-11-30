package tr.olgun.kalangun;

import android.app.Activity;
import android.content.*;
import android.graphics.Canvas;
import android.os.*;
import android.view.*;
import android.widget.*;

public class GroupPage extends Activity {
    String group;
    Board board;
    boolean pinWhenFocused;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable refresh=new Runnable(){public void run(){board.invalidate();timer.postDelayed(this,60000);}};
    static Intent open(Context c,String group){return new Intent(c,GroupPage.class).putExtra("group",group);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);group=getIntent().getStringExtra("group");
        pinWhenFocused=state==null?getIntent().getBooleanExtra("pin",false):state.getBoolean("pin");
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);
        root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in;});
        TextView title=new TextView(this);title.setText("Kalan Gün");title.setGravity(Gravity.CENTER);
        title.setTextSize(20);title.setBackgroundColor(0xff000000);title.setTextColor(-1);root.addView(title);
        title.setOnClickListener(v->HeaderMenu.show(this,()->openPicker(HeaderMenu.RANGE),()->openPicker(HeaderMenu.CALENDAR)));
        title.setFocusable(true);
        board=new Board();root.addView(board,new LinearLayout.LayoutParams(-1,0,1));
        Button pin=new Button(this);pin.setText("Ana Ekrana Ekle");pin.setTextColor(0xff000000);pin.setBackgroundTintList(android.content.res.ColorStateList.valueOf(HeaderMenu.BLUE));pin.setAllCaps(false);
        pin.setOnClickListener(v->GroupWidget.pin(this,group));root.addView(pin);setContentView(root);
    }
    private void openPicker(String action){startActivity(new Intent(this,Picker.class).setAction(action));}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);
        if(focus&&pinWhenFocused){pinWhenFocused=false;GroupWidget.pin(this,group);}
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("pin",pinWhenFocused);}
    @Override protected void onResume(){super.onResume();refresh.run();}
    @Override protected void onPause(){timer.removeCallbacks(refresh);super.onPause();}
    final class Board extends View{
        GroupGrid grid;
        Board(){super(GroupPage.this);setContentDescription("Kalan gün sırasına göre toplu sayaçlar");}
        @Override protected void onDraw(Canvas c){grid=new GroupGrid(GroupPage.this,group,getWidth(),getHeight());grid.draw(c);}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_UP&&grid!=null){
                String key=grid.at(e.getX(),e.getY());
                if(key!=null){performClick();startActivity(new Intent(GroupPage.this,Picker.class).putExtra("counterKey",key));}
            }
            return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
