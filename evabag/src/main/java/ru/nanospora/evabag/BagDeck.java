package ru.nanospora.evabag;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;

/** Two stacked, stateful pages. Wallpaper and the floating header stay put during the flip. */
final class BagDeck extends FrameLayout {
    private final FrameLayout stack,card;
    private final View models,apps;
    private final Edge edge;
    private final boolean night;
    private final Runnable changeTab;
    private boolean appPage,initialized,swipeReady;
    private float downX,downY;
    private ValueAnimator transition;
    BagDeck(Context c,View header,View models,View apps,boolean night,Runnable changeTab){
        super(c);
        this.night=night;this.models=models;this.apps=apps;this.changeTab=changeTab;
        setClipChildren(false);setClipToPadding(false);
        setBackground(new Wallpaper(c,false,false,night));
        stack=new FrameLayout(c);
        stack.setClipChildren(false);stack.setClipToPadding(false);
        addView(stack,new LayoutParams(-1,-1));
        edge=new Edge(c);
        edge.setOnClickListener(v->flip(false,changeTab));
        edge.setFocusable(true);
        stack.addView(edge,new LayoutParams(0,0));
        card=new FrameLayout(c);
        card.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,Outline o){
                o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(25));
            }
        });
        card.setClipToOutline(true);
        card.setElevation(dp(9));
        card.setOutlineAmbientShadowColor(night?0xff180d28:0xff725581);
        card.setOutlineSpotShadowColor(night?0xff0b0517:0xff51395d);
        card.addView(models,new LayoutParams(-1,-1));
        card.addView(apps,new LayoutParams(-1,-1));
        stack.addView(card,new LayoutParams(0,0));
        header.setBackground(glass(28,night?0xff55456c:0xfffbf5ff,
            night?0xff322a47:0xffecdef7,night?0xff866f9b:0xffd9c3e9));
        header.setElevation(dp(13));
        header.setOutlineAmbientShadowColor(night?0xff180d28:0xff725581);
        header.setOutlineSpotShadowColor(night?0xff0b0517:0xff51395d);
        var params=new LayoutParams(-1,dp(57),Gravity.TOP);
        params.setMargins(dp(9),dp(9),dp(9),0);
        addView(header,params);
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable glass(float radius,int top,int bottom,int stroke){
        var fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        fill.setCornerRadius(dp(radius));fill.setStroke(dp(1),stroke);return fill;
    }
    void expose(boolean showApps){
        if(initialized&&appPage==showApps)return;
        initialized=true;appPage=showApps;
        models.setVisibility(showApps?GONE:VISIBLE);
        apps.setVisibility(showApps?VISIBLE:GONE);
        int base=dp(9),reveal=dp(39),top=dp(78);
        var front=new LayoutParams(-1,-1);
        front.setMargins(base+(showApps?reveal:0),top,base+(showApps?0:reveal),base);
        card.setLayoutParams(front);
        card.setBackground(new LayerDrawable(new Drawable[]{new Wallpaper(getContext(),showApps,true,night),
            glass(25,0x00000000,0x00000000,night?0x66b59bcf:0x80745695)}));
        var back=new LayoutParams(reveal+dp(32),-1,showApps?Gravity.LEFT:Gravity.RIGHT);
        back.setMargins(base,top+dp(14),base,base+dp(14));
        edge.setLayoutParams(back);
        var plate=glass(0,night?0xff473550:0xffeadcf3,night?0xff201a32:0xffd9c6ed,
            night?0x67aa91c4:0x996e5387);
        float r=dp(25);
        plate.setCornerRadii(showApps?new float[]{r,r,0,0,0,0,r,r}:new float[]{0,0,r,r,r,r,0,0});
        edge.setBackground(new RippleDrawable(ColorStateList.valueOf(night?0x46e7c9ff:0x307c559e),plate,null));
        edge.setContentDescription(showApps?"Открыть модели":"Открыть приложения");
        edge.invalidate();
    }
    boolean isFlipping(){return transition!=null;}
    void flip(boolean swipe,Runnable commit){
        if(transition!=null)return;
        if(!isShown()||getWidth()==0||!ValueAnimator.areAnimatorsEnabled()){commit.run();return;}
        // Like ShadowTabs.flipDirection, use the destination, not the current face.
        boolean towardApps=!appPage;
        int side=(towardApps?1:-1)*(swipe?-1:1);
        stack.setCameraDistance(Math.max(dp(1250),getWidth()*1.8f));
        final boolean[] swapped={false};
        transition=ValueAnimator.ofFloat(0f,1f);
        transition.setDuration(460);
        transition.setInterpolator(new PathInterpolator(.38f,0f,.62f,1f));
        transition.addUpdateListener(a->{
            float t=(float)a.getAnimatedValue();
            if(t>=.5f&&!swapped[0]){swapped[0]=true;commit.run();}
            float travel=t<.5f?2*t:2*(1-t);
            stack.setRotationY((t<.5f?side:-side)*88*travel);
            stack.setScaleX(1-.045f*travel);
            stack.setScaleY(1-.045f*travel);
            stack.setTranslationY(-dp(15)*travel);
            stack.setAlpha(1-.42f*travel);
        });
        transition.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                transition=null;
                stack.setRotationY(0);stack.setScaleX(1);stack.setScaleY(1);
                stack.setAlpha(1);stack.setTranslationY(0);
            }
        });
        transition.start();
    }
    @Override protected void onDetachedFromWindow(){
        if(transition!=null)transition.cancel();
        super.onDetachedFromWindow();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(transition!=null)return true;
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();
            swipeReady=downY>=card.getTop();
        } else if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
            swipeReady=false;
        } else if(swipeReady&&e.getActionMasked()==MotionEvent.ACTION_MOVE){
            float dx=e.getX()-downX,dy=e.getY()-downY;
            if(Math.abs(dy)>dp(12)&&Math.abs(dy)*1.15f>=Math.abs(dx))swipeReady=false;
            if(swipeReady&&(appPage?dx:-dx)>dp(48)&&Math.abs(dx)>Math.abs(dy)*1.65f){
                swipeReady=false;flip(true,changeTab);return true;
            }
        }
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e){return transition!=null||super.onTouchEvent(e);}
    private final class Edge extends View {
        private final TextPaint pen=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        Edge(Context c){
            super(c);pen.setColor(night?0xffefdefd:0xff563778);
            pen.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            pen.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,17,getResources().getDisplayMetrics()));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);info.setClassName(Button.class.getName());
        }
        @Override protected void onDraw(Canvas c){
            String value=appPage?"Модели":"Приложения";
            value=TextUtils.ellipsize(value,pen,Math.max(dp(15),getHeight()-dp(28)),TextUtils.TruncateAt.END).toString();
            var fm=pen.getFontMetrics();
            c.save();c.translate(appPage?dp(20):getWidth()-dp(20),getHeight()*.49f);
            c.rotate(appPage?-90:90);
            c.drawText(value,-pen.measureText(value)/2,-(fm.ascent+fm.descent)/2,pen);
            c.restore();
        }
    }
    /** Low-contrast, local wallpaper; shader geometry is rebuilt only on resize. */
    private static final class Wallpaper extends Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean chat,inside,night;
        private final float density;
        private LinearGradient shades;
        Wallpaper(Context a,boolean chat,boolean inside,boolean night){
            this.chat=chat;this.inside=inside;this.night=night;density=a.getResources().getDisplayMetrics().density;
        }
        @Override protected void onBoundsChange(Rect b){
            if(b.height()>0)shades=new LinearGradient(b.left,b.top,b.right,b.bottom,night?(chat
                ?new int[]{0xff25213c,0xff1a2438,0xff17172d}
                :new int[]{0xff2a2042,0xff29213c,0xff17162b}):(chat?new int[]{0xffe9e9ff,0xffe8effb,0xfff1edf9}:new int[]{0xffeee3fa,0xfff2e9ff,0xffecebfb}),null,Shader.TileMode.CLAMP);
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();if(shades==null)return;
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xffffffff);paint.setShader(shades);
            c.drawRect(b,paint);paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(density);
            paint.setColor(night?(inside?0x24bfa9e9:0x1ad1b8ec):(inside?0x229064b8:0x228662af));
            float pitch=77*density;
            for(int j=0;j*pitch<b.height();j++){
                for(int i=-1;i*pitch<b.width();i++){
                    float x=b.left+(i+.48f+(j%2)*.5f)*pitch,y=b.top+(j+.44f)*pitch;
                    int shape=Math.floorMod(i+2*j,4);
                    float r=(shape==2?7:5)*density;
                    if(shape==0){
                        c.drawLine(x-r,y,x+r,y,paint);c.drawLine(x,y-r,x,y+r,paint);
                        c.drawCircle(x+11*density,y-9*density,1.2f*density,paint);
                    }else if(shape==1){
                        c.drawArc(x-r,y-r,x+r,y+r,48,260,false,paint);
                        c.drawArc(x-r*.45f,y-r,x+r*1.05f,y+r*.60f,58,246,false,paint);
                    }else if(shape==2){
                        c.drawRoundRect(x-r,y-r*.65f,x+r,y+r*.58f,r*.55f,r*.55f,paint);
                        c.drawLine(x-r*.49f,y+r*.58f,x-r*.66f,y+r,paint);
                    }else{
                        c.drawCircle(x,y,1.8f*density,paint);
                        c.drawCircle(x+7*density,y-4*density,1.1f*density,paint);
                    }
                }
            }
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
}
