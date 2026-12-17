package com.kuro.carrompro;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PointF;
import android.graphics.RectF;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight, dependency-free first-pass detector for Carrom Pool frames.
 * Coordinates returned by this class are in source-bitmap pixels.
 *
 * This is a calibration/prototype detector, not a trained ML model. It uses
 * pocket-sized dark components and coin-colour components. Actual gameplay
 * validation and threshold tuning are still required.
 */
public final class BoardVision {
    public static final int WHITE = 0, BLACK = 1, QUEEN = 2, UNKNOWN = 3;

    public static final class Coin {
        public final PointF center;
        public final float radius;
        public final int type;
        /** Position normalized to the detected board rectangle (0..1). */
        public final PointF boardPosition;
        Coin(float x, float y, float r, int t, float nx, float ny) {
            center = new PointF(x, y); radius = r; type = t;
            boardPosition = new PointF(nx, ny);
        }
    }

    public static final class Result {
        public boolean boardFound;
        public RectF board = new RectF();
        public final List<PointF> pockets = new ArrayList<>();
        public final List<Coin> coins = new ArrayList<>();
        public PointF striker;
        /** Striker position normalized against the detected board rectangle. */
        public PointF strikerBoardPosition;
        /** Best coin intersected by the detected aiming ray, if one is found. */
        public Coin selectedCoin;
        public PointF aimTip;
        public boolean aiming;
        public float aimAngle;
    }

    private static final class Component {
        float sx, sy;
        int count, minX, minY, maxX, maxY;
        Component(int x, int y) {
            sx=x; sy=y; count=1; minX=maxX=x; minY=maxY=y;
        }
        void add(int x,int y) {
            sx+=x; sy+=y; count++;
            if(x<minX)minX=x; if(x>maxX)maxX=x;
            if(y<minY)minY=y; if(y>maxY)maxY=y;
        }
        float cx(){return sx/count;} float cy(){return sy/count;}
        float radius(){return (maxX-minX+maxY-minY)*0.25f;}
    }

    public Result detect(Bitmap source) {
        Result out = new Result();
        if (source == null || source.isRecycled()) return out;
        int sw=source.getWidth(), sh=source.getHeight();
        if(sw<100 || sh<100)return out;

        // Bound CPU/memory on entry-level devices. Process at <=360 px width.
        int w=Math.min(360,sw);
        int h=Math.max(1,Math.round(sh*(w/(float)sw)));
        Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);
        int[] px=new int[w*h];
        small.getPixels(px,0,w,0,0,w,h);
        if(small!=source)small.recycle();

        boolean[] dark=new boolean[w*h];
        for(int i=0;i<px.length;i++){
            int c=px[i], r=Color.red(c),g=Color.green(c),b=Color.blue(c);
            int lum=(r*30+g*59+b*11)/100;
            dark[i]=lum<42 && Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<45;
        }
        List<Component> darkBlobs=components(dark,w,h,120,2600);
        List<Component> pockets=selectFourPockets(darkBlobs,w,h);
        if(pockets.size()==4){
            float minX=Float.MAX_VALUE,minY=Float.MAX_VALUE,maxX=0,maxY=0;
            for(Component p:pockets){
                float x=p.cx(),y=p.cy();
                out.pockets.add(new PointF(x*sw/(float)w,y*sh/(float)h));
                minX=Math.min(minX,x);maxX=Math.max(maxX,x);
                minY=Math.min(minY,y);maxY=Math.max(maxY,y);
            }
            // Pocket centres form a stable inner reference rectangle.
            float padX=(maxX-minX)*0.035f,padY=(maxY-minY)*0.035f;
            out.board.set((minX+padX)*sw/(float)w,(minY+padY)*sh/(float)h,
                    (maxX-padX)*sw/(float)w,(maxY-padY)*sh/(float)h);
            out.boardFound=out.board.width()>out.board.height()*0.65f;
        }
        if(!out.boardFound)return out;

        // Color masks isolate individual pucks; component area filters reject
        // text, board markings and small decorative details.
        boolean[] coinMask=new boolean[w*h];
        for(int y=Math.max(0,(int)(out.board.top*h/sh));y<Math.min(h,(int)(out.board.bottom*h/sh));y++){
            for(int x=Math.max(0,(int)(out.board.left*w/sw));x<Math.min(w,(int)(out.board.right*w/sw));x++){
                int c=px[y*w+x],r=Color.red(c),g=Color.green(c),b=Color.blue(c);
                int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));
                boolean white= r>165 && g>155 && b>145 && hi-lo<48;
                boolean black= r<105 && g<115 && b<125 && hi-lo<65;
                boolean red= r>145 && r>g*1.35f && r>b*1.25f;
                coinMask[y*w+x]=white||black||red;
            }
        }
        List<Component> blobs=components(coinMask,w,h,18,650);
        float scaleX=sw/(float)w,scaleY=sh/(float)h;
        for(Component c:blobs){
            float ratio=(c.maxX-c.minX+1f)/(c.maxY-c.minY+1f);
            if(ratio<0.62f||ratio>1.6f)continue;
            int cx=Math.max(0,Math.min(w-1,Math.round(c.cx())));
            int cy=Math.max(0,Math.min(h-1,Math.round(c.cy())));
            int color=px[cy*w+cx],r=Color.red(color),g=Color.green(color),b=Color.blue(color);
            int type=(r>145&&r>g*1.35f&&r>b*1.25f)?QUEEN:
                    (r<105&&g<115&&b<125?BLACK:WHITE);
            float screenX=c.cx()*scaleX, screenY=c.cy()*scaleY;
            float boardX=(screenX-out.board.left)/Math.max(1f,out.board.width());
            float boardY=(screenY-out.board.top)/Math.max(1f,out.board.height());
            Coin coin=new Coin(screenX,screenY,
                    c.radius()*(scaleX+scaleY)*0.5f,type,boardX,boardY);
            out.coins.add(coin);
        }

        // The striker is the brightest white puck in the player's lower launch
        // lane. The lane can vary with orientation; this is a first-pass rule.
        float best=-Float.MAX_VALUE;
        for(Coin coin:out.coins){
            if(coin.type!=WHITE)continue;
            float nx=(coin.center.x-out.board.left)/Math.max(1f,out.board.width());
            float ny=(coin.center.y-out.board.top)/Math.max(1f,out.board.height());
            if(ny>0.70f && ny<1.08f && nx>0.12f && nx<0.88f){
                float score=ny-Math.abs(nx-0.5f)*0.2f;
                if(score>best){best=score;out.striker=coin.center;out.strikerBoardPosition=coin.boardPosition;}
            }
        }

        // Detect bright dotted aim guide pixels by angular voting from striker.
        if(out.striker!=null){
            float sx=out.striker.x/scaleX, sy=out.striker.y/scaleY;
            int left=Math.max(0,(int)(out.board.left/scaleX));
            int right=Math.min(w,(int)(out.board.right/scaleX));
            int top=Math.max(0,(int)(out.board.top/scaleY));
            int bottom=Math.min(h,(int)(out.board.bottom/scaleY));
            final int bins=90;
            int[] votes=new int[bins];
            float maxRadius=Math.min(w,h)*0.34f;
            for(int y=top;y<bottom;y++) for(int x=left;x<right;x++){
                float dx=x-sx,dy=y-sy,dist=(float)Math.hypot(dx,dy);
                if(dist<10f||dist>maxRadius)continue;
                int color=px[y*w+x],r=Color.red(color),g=Color.green(color),b=Color.blue(color);
                int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));
                if(hi>205&&hi-lo<38){
                    float a=(float)Math.atan2(dy,dx);
                    int bin=(int)((a+(float)Math.PI)*(bins/(2f*(float)Math.PI)));
                    if(bin>=0&&bin<bins)votes[bin]++;
                }
            }
            int bestBin=-1,bestVotes=0;
            for(int i=0;i<bins;i++){
                int score=votes[i]+votes[(i+bins-1)%bins]+votes[(i+1)%bins];
                if(score>bestVotes){bestVotes=score;bestBin=i;}
            }
            if(bestBin>=0&&bestVotes>=8){
                float angle=((bestBin+0.5f)*(2f*(float)Math.PI/bins))-(float)Math.PI;
                float dx=(float)Math.cos(angle),dy=(float)Math.sin(angle),t=Float.MAX_VALUE;
                if(dx>0)t=Math.min(t,(right-sx)/dx);else if(dx<0)t=Math.min(t,(left-sx)/dx);
                if(dy>0)t=Math.min(t,(bottom-sy)/dy);else if(dy<0)t=Math.min(t,(top-sy)/dy);
                if(t>0&&t<Float.MAX_VALUE){
                    out.aimAngle=angle;
                    out.aimTip=new PointF((sx+dx*t)*scaleX,(sy+dy*t)*scaleY);
                    float bestRay=Float.MAX_VALUE;
                    for(Coin coin:out.coins){
                        float vx=coin.center.x/scaleX-sx,vy=coin.center.y/scaleY-sy;
                        float along=vx*dx+vy*dy;
                        float perpendicular=Math.abs(vx*dy-vy*dx);
                        if(along>0&&perpendicular<coin.radius/Math.max(scaleX,scaleY)+5f&&along<bestRay){
                            bestRay=along;out.selectedCoin=coin;
                        }
                    }
                    out.aiming=true;
                }
            }
        }
        return out;
    }

    private static List<Component> selectFourPockets(List<Component> all,int w,int h){
        List<Component> result=new ArrayList<>();
        if(all.size()<4)return result;
        // Pick large near-circular components nearest the four board quadrants.
        float[][] targets={{0.08f,0.28f},{0.92f,0.28f},{0.08f,0.72f},{0.92f,0.72f}};
        boolean[] used=new boolean[all.size()];
        for(float[] t:targets){
            int best=-1;float cost=Float.MAX_VALUE;
            for(int i=0;i<all.size();i++)if(!used[i]){
                Component c=all.get(i);
                float ratio=(c.maxX-c.minX+1f)/(c.maxY-c.minY+1f);
                if(ratio<0.55f||ratio>1.8f)continue;
                float dx=c.cx()/w-t[0],dy=c.cy()/h-t[1];
                float d=dx*dx+dy*dy;
                if(d<cost){cost=d;best=i;}
            }
            if(best>=0){used[best]=true;result.add(all.get(best));}
        }
        if(result.size()!=4)result.clear();
        return result;
    }

    private static List<Component> components(boolean[] mask,int w,int h,int min,int max){
        boolean[] seen=new boolean[mask.length];
        int[] queue=new int[mask.length];
        List<Component> out=new ArrayList<>();
        for(int i=0;i<mask.length;i++){
            if(!mask[i]||seen[i])continue;
            int head=0,tail=0;queue[tail++]=i;seen[i]=true;
            Component c=new Component(i%w,i/w);
            while(head<tail){
                int at=queue[head++],x=at%w,y=at/w;c.add(x,y);
                if(x>0 && mask[at-1] && !seen[at-1]){seen[at-1]=true;queue[tail++]=at-1;}
                if(x+1<w && mask[at+1] && !seen[at+1]){seen[at+1]=true;queue[tail++]=at+1;}
                if(y>0 && mask[at-w] && !seen[at-w]){seen[at-w]=true;queue[tail++]=at-w;}
                if(y+1<h && mask[at+w] && !seen[at+w]){seen[at+w]=true;queue[tail++]=at+w;}
            }
            if(c.count>=min&&c.count<=max)out.add(c);
        }
        return out;
    }
}
