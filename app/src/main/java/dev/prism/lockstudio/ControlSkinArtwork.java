package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.*;
import java.time.ZonedDateTime;

/** Artwork replaces only verified native control pixels. Android still owns every touch target. */
final class ControlSkinArtwork {
    final SceneRenderer scene=new SceneRenderer();
    private final Context context;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    // Tested scene implementation: LockscreenBehindScrimKt composites alpha51 black over wallpaper.
    private final ColorMatrixColorFilter nativeDim=new ColorMatrixColorFilter(new ColorMatrix(new float[]{.8f,0,0,0,0, 0,.8f,0,0,0, 0,0,.8f,0,0, 0,0,0,1,0}));
    ControlSkinArtwork(Context c) {context=c;scene.load(c);}
    void release(){scene.release();}
    void drawBackdrop(Canvas c,int w,int h,SceneSettings style) {
        scene.loadIfChanged(context);
        scene.draw(c,w,h,style,ZonedDateTime.now(),NativeClock.active(context),false);
        c.drawColor(0x33000000);
    }
    void draw(Canvas c,int w,int h,SceneSettings style,ControlSkinState state) {
        scene.loadIfChanged(context);
        for(ControlSkinState.Item item:state.items) {
            RectF r=new RectF(item.bounds);
            if("sensor".equals(item.kind)) {
                // Keep the whole optical sensor region untouched. Decorate only outside its native disc.
                Path ring=new Path();float radius=r.width()*.5f;
                ring.addCircle(r.centerX(),r.centerY(),radius+w*.009f,Path.Direction.CW);
                ring.addCircle(r.centerX(),r.centerY(),radius+w*.004f,Path.Direction.CCW);
                material(c,w,h,style,ring,r);continue;
            }
            if("date".equals(item.kind) || item.kind.startsWith("weather")) {
                if(item.kind.startsWith("weather:")) {
                    patch(c,w,h,style,r,false);
                    float size=Math.min(r.height()*.48f,r.width()*.36f);
                    Path glyph=icon(item.kind);Matrix m=new Matrix();m.setScale(size/100,size/100);
                    m.postTranslate(r.left,r.centerY()-size/2);glyph.transform(m);
                    material(c,w,h,style,glyph,r);
                    r.left+=Math.min(r.height()*.55f,r.width()*.42f);
                } else if("weather".equals(item.kind)) {
                    // Unknown conditions retain their real native icon.
                    r.left+=Math.min(r.height()*.55f,r.width()*.42f);
                }
                patch(c,w,h,style,r,false);
                Path text=new Path();paint.reset();paint.setAntiAlias(true);
                paint.setTypeface(FontCatalog.face(context,style.font,style.customFont));paint.setTextSize(r.height()*.43f);
                float fit=Math.min(1f,r.width()/Math.max(1,paint.measureText(item.text)));paint.setTextSize(paint.getTextSize()*fit);
                float x=r.centerX()-paint.measureText(item.text)/2f;
                float y=r.centerY()-(paint.ascent()+paint.descent())/2f;
                paint.getTextPath(item.text,0,item.text.length(),x,y,text);
                Path clean=new Path();if(clean.op(text,new Path(),Path.Op.UNION))text=clean;material(c,w,h,style,text,r);continue;
            }
            patch(c,w,h,style,r,true);
            Path disc=new Path();disc.addOval(r,Path.Direction.CW);
            // A translucent glass lens keeps artwork readable; a fine rim follows the clock color.
            paint.reset();paint.setAntiAlias(true);paint.setColorFilter(nativeDim);
            if(style.style==0) {
                paint.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{0x40ffffff,0x12101724,0x55485865},null,Shader.TileMode.CLAMP));
                c.drawPath(disc,paint);paint.setShader(null);
            } else if(style.style==2) {
                paint.setColor((style.clockColor() & 0xffffff)|0x38000000);c.drawPath(disc,paint);
            }
            Path rim=new Path();rim.addOval(r,Path.Direction.CW);RectF inner=new RectF(r);inner.inset(w*.0015f,w*.0015f);rim.addOval(inner,Path.Direction.CCW);
            material(c,w,h,style,rim,r);
            Path glyph=icon(item.kind);Matrix m=new Matrix();float size=r.width()*.48f;m.setScale(size/100,size/100);m.postTranslate(r.centerX()-size/2,r.centerY()-size/2);glyph.transform(m);
            material(c,w,h,style,glyph,r);
        }
    }
    private void patch(Canvas c,int w,int h,SceneSettings s,RectF r,boolean round) {
        int save=c.save();if(round){Path p=new Path();p.addOval(r,Path.Direction.CW);c.clipPath(p);}else c.clipRect(r);
        drawBackdrop(c,w,h,s);c.restoreToCount(save);
    }
    private void material(Canvas c,int w,int h,SceneSettings s,Path path,RectF r) {
        RectF layer=new RectF();path.computeBounds(layer,true);layer.inset(-w*.005f,-w*.005f);
        Paint composite=new Paint();composite.setAlpha(Math.round(s.opacity*255));composite.setColorFilter(nativeDim);
        int save=c.saveLayer(layer,composite);scene.drawMaterial(c,w,h,s,path,r);c.restoreToCount(save);
    }
    static Path icon(String kind) {
        Path line=new Path();
        if(kind.startsWith("weather:")) {
            String condition=kind.substring(8);
            if("fog".equals(condition)) {
                for(int y=28;y<=76;y+=24){line.moveTo(8,y);line.lineTo(92,y);}
            } else {
                line.moveTo(23,63);line.cubicTo(0,63,0,32,23,32);line.cubicTo(25,6,65,7,69,32);
                line.cubicTo(98,26,107,63,78,63);line.close();
                if("partly-cloudy".equals(condition)){line.moveTo(81,5);line.lineTo(81,18);line.moveTo(90,14);line.lineTo(99,14);}
                if("rain".equals(condition))for(int x=26;x<=78;x+=26){line.moveTo(x,76);line.lineTo(x-7,91);}
                if("snow".equals(condition))for(int x=26;x<=78;x+=26){line.moveTo(x,76);line.lineTo(x,94);line.moveTo(x-7,80);line.lineTo(x+7,90);line.moveTo(x-7,90);line.lineTo(x+7,80);}
                if("storm".equals(condition)){line.moveTo(55,70);line.lineTo(40,83);line.lineTo(59,83);line.lineTo(44,98);}
            }
        } else if("fingerprint".equals(kind)) {
            line.moveTo(12,42);line.cubicTo(12,0,88,0,88,42);
            line.moveTo(23,63);line.cubicTo(4,7,91,9,77,64);
            line.moveTo(34,78);line.cubicTo(10,30,68,18,66,48);line.cubicTo(65,74,76,82,88,81);
            line.moveTo(49,40);line.cubicTo(40,52,45,77,65,91);
            line.moveTo(17,76);line.cubicTo(20,86,28,93,37,96);
        } else if("wallet".equals(kind)) {
            line.addRoundRect(5,18,95,83,13,13,Path.Direction.CW);line.moveTo(8,31);line.lineTo(88,31);
            line.addRoundRect(66,43,96,64,5,5,Path.Direction.CW);
        } else if("camera".equals(kind)) {
            line.moveTo(8,30);line.lineTo(29,30);line.lineTo(37,17);line.lineTo(63,17);line.lineTo(71,30);line.lineTo(92,30);line.lineTo(92,84);line.lineTo(8,84);line.close();line.addCircle(50,55,19,Path.Direction.CW);
        } else {
            line.moveTo(34,73);line.lineTo(34,16);line.lineTo(80,8);line.lineTo(80,62);
            line.addOval(8,61,34,84,Path.Direction.CW);line.addOval(54,50,80,73,Path.Direction.CW);
        }
        Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);stroke.setStyle(Paint.Style.STROKE);stroke.setStrokeWidth(7);stroke.setStrokeCap(Paint.Cap.ROUND);stroke.setStrokeJoin(Paint.Join.ROUND);
        Path fill=new Path();stroke.getFillPath(line,fill);Path united=new Path();united.op(fill,new Path(),Path.Op.UNION);return united;
    }
}
