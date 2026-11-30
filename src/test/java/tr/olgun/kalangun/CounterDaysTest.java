package tr.olgun.kalangun;

import java.time.LocalDate;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CounterDaysTest {
    @Test public void countContinuesAcrossTargetAndYearBoundary(){
        LocalDate target=LocalDate.of(2026,12,31);
        for(int offset=-2;offset<=3;offset++)
            assertEquals(-offset,Counter.remainingDays(target,target.plusDays(offset)));
    }
}
