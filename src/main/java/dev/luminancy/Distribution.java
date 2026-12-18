package dev.luminancy;

/** Integer-only local settling and equal sharing. No world or rendering state. */
final class Distribution {
  static void level(int[] a,int capacity) {
    long sum=0;
    for(int v:a)sum+=v;
    int target=(int)(sum/a.length);
    long remainder=sum;
    int[] plan=a.clone();
    for(int i=1;i<a.length;i++) {
      if(Math.abs((long)a[i]-target)>1) plan[i]=Math.min(target,Math.max(capacity,a[i]));
      remainder-=plan[i];
    }
    // Keep any capacity overflow at its donors. Never lend an unpaid unit to a neighbor.
    int max=Math.max(capacity,a[0]);
    for(int i=1;i<a.length&&remainder>max;i++){
      int back=(int)Math.min(remainder-max,Math.max(0,a[i]-plan[i]));
      plan[i]+=back;remainder-=back;
    }
    for(int i=1;i<a.length&&remainder<0;i++){
      int back=(int)Math.min(-remainder,Math.max(0,plan[i]-a[i]));
      plan[i]-=back;remainder+=back;
    }
    plan[0]=(int)remainder;
    System.arraycopy(plan,0,a,0,a.length);
  }

  /** Allocate counted ingredients without changing the stacks or charging a slot twice. */
  static int[] allocate(int[] stock,boolean[][] fits,int[] counts) {
    int[] remaining=stock.clone();
    int[][] used=new int[counts.length][6];
    for(int c=0;c<counts.length;c++)for(int n=0;n<counts[c];n++)
      if(!assign(c,new boolean[6],remaining,used,fits))return null;
    int[] spent=new int[6];
    for(int i=0;i<6;i++)spent[i]=stock[i]-remaining[i];
    return spent;
  }
  // Find an augmenting path to an unused item. A narrow ingredient can displace
  // an earlier broad tag match, provided the displaced item can be paid elsewhere.
  private static boolean assign(int c,boolean[] seen,int[] stock,int[][] used,boolean[][] fits){
    for(int i=0;i<6;i++)if(fits[c][i]&&!seen[i]){
      seen[i]=true;
      if(stock[i]>0){stock[i]--;used[c][i]++;return true;}
      for(int k=0;k<used.length;k++)if(k!=c&&used[k][i]>0&&assign(k,seen,stock,used,fits)){
        used[k][i]--;used[c][i]++;return true;
      }
    }
    return false;
  }

  static int[] divide(int supply,int[] acceptance,int cursor) {
    int[] result=new int[acceptance.length];
    while(supply>0) {
      int count=0;
      for(int i=0;i<result.length;i++) if(result[i]<acceptance[i])count++;
      if(count==0) break;
      int share=Math.max(1,supply/count);
      for(int i=0;i<result.length && supply>0;i++) {
        int k=Math.floorMod(cursor+i,result.length);
        int n=Math.min(supply,Math.min(share,acceptance[k]-result[k]));
        result[k]+=n;supply-=n;
      }
    }
    return result;
  }
}
