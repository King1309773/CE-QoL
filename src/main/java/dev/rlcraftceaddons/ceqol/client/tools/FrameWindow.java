package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.Arrays;

/** A fixed rolling window. Only sort a scratch copy when the display refreshes. */
final class FrameWindow {
    private final long[] samples=new long[600], scratch=new long[600];
    private int cursor, count;
    private long total;
    void clear() { cursor=count=0; total=0; }
    void add(long ns) {
        if (ns<=0) return;
        if (count==samples.length) total-=samples[cursor];
        else count++;
        total+=ns;
        samples[cursor]=ns;
        cursor=(cursor+1)%samples.length;
    }
    double millis() { return count==0?0:total/1e6/count; }
    double fps() { return count==0?0:1e9*count/total; }
    double low() {
        if (count==0) return 0;
        System.arraycopy(samples,0,scratch,0,count);
        Arrays.sort(scratch,0,count);
        int n=(count+99)/100;
        long sum=0;
        for (int i=count-n;i<count;i++) sum+=scratch[i];
        return 1e9*n/sum;
    }
}
