package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;

/** Best parenthesization for a fixed left-to-right order. The tool is always input 0. */
final class AnvilRoute {
    final int first, penalty, cost, total, expensive;
    final AnvilRoute left,right;

    private AnvilRoute(int first,int penalty) {
        this.first=first;
        this.penalty=Math.min(1000000,Math.max(0,penalty));
        left=right=null;
        total=cost=expensive=0;
    }

    private AnvilRoute(AnvilRoute a,AnvilRoute b,int weight) {
        left=a; right=b;
        first=a.first;
        penalty=Math.min(1000000,2*Math.max(a.penalty,b.penalty)+1);
        cost=a.penalty+b.penalty+weight;
        total=a.total+b.total+cost;
        expensive=a.expensive+b.expensive+(cost>=40?1:0);
    }

    private boolean better(AnvilRoute old) {
        return old==null || expensive<old.expensive || expensive==old.expensive && total<old.total;
    }

    static AnvilRoute solve(int[] penalties,int[] bookWeights,int[] toolWeights) {
        int n=penalties.length;
        int[] books=new int[n+1],tools=new int[n+1];
        for (int i=0;i<n;i++) {
            books[i+1]=books[i]+bookWeights[i];
            tools[i+1]=tools[i]+toolWeights[i];
        }
        List<Map<Integer,AnvilRoute>> states=new ArrayList<>();
        for (int i=0;i<n*n;i++) states.add(new HashMap<>());
        for(int i=0;i<n;i++) {
            AnvilRoute item=new AnvilRoute(i,penalties[i]);
            states.get(i*n+i).put(item.penalty,item);
        }
        for(int length=2;length<=n;length++) for(int start=0;start+length<=n;start++) {
            int end=start+length-1;
            Map<Integer,AnvilRoute> best=states.get(start*n+end);
            int[] weights=start==0 ? tools : books;
            for(int split=start;split<end;split++) {
                int weight=weights[end+1]-weights[split+1];
                for(AnvilRoute a:states.get(start*n+split).values())
                    for(AnvilRoute b:states.get((split+1)*n+end).values()) {
                        AnvilRoute candidate=new AnvilRoute(a,b,weight);
                        if(candidate.better(best.get(candidate.penalty))) best.put(candidate.penalty,candidate);
                    }
            }
        }
        AnvilRoute result=null;
        for(AnvilRoute path:states.get(n-1).values()) if(path.better(result)) result=path;
        return result;
    }
}
