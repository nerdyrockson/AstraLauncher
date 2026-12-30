package com.gathin.tvhome;

import android.graphics.*;
import android.view.View;

/** Sample only our built-in wave artwork. No screen captures or background rendering. */
@androidx.annotation.RequiresApi(33)
final class WaveLens {
    private static Bitmap waves, diffuse;
    private boolean wasSoft;
    private int previous;
    private static int cachedVariant;
    private static final String PROGRAM =
        "uniform shader waves; uniform float2 origin; uniform float2 scale;"+
        "uniform float2 extent; uniform float radius;"+
        "half4 main(float2 p){"+
        "float2 q=p-extent*0.5; float2 corner=abs(q)-extent*0.5+radius;"+
        "float2 arc=max(corner,float2(0)); float edge=radius-length(arc)-min(max(corner.x,corner.y),0.0);"+
        "float2 normal=sign(q)*arc/max(length(arc),0.001);"+
        "float lens=1.0-smoothstep(0.0,12.0,edge);"+
        "float2 uv=origin+(p-0.085*q+normal*(lens*15.0))*scale;"+
        "half4 sampleColor=waves.eval(uv);"+
        "return half4(sampleColor.rgb+half3(0.03,0.065,0.09)*half(lens),1.0);}";
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] loc=new int[2];
    private boolean failed;
    private RuntimeShader shader;
    void draw(Canvas c,View owner,float x,float y,float width,float height,float radius,float units){
        if(failed||!c.isHardwareAccelerated())return;
        View root=owner.getRootView().findViewById(android.R.id.content);
        if(root==null||!(root.getBackground() instanceof BlueWaves)||root.getWidth()==0)return;
        try{
            BlueWaves wave=(BlueWaves)root.getBackground();
            int variant=wave.variant;
            if(shader==null||wasSoft!=Liquid.soft||previous!=variant){
                previous=variant;
                wasSoft=Liquid.soft;
                if(waves==null||cachedVariant!=variant){
                    cachedVariant=variant;diffuse=null;
                    waves=Bitmap.createBitmap(480,270,Bitmap.Config.ARGB_8888);
                    BlueWaves sample=new BlueWaves(variant);sample.setBounds(0,0,480,270);sample.draw(new Canvas(waves));
                    if(wave.light || variant>=2)new Canvas(waves).drawColor(Liquid.tone(wave.light?0xbf10203a:0x66071328));
                }
                if(wasSoft&&diffuse==null){
                    Bitmap small=Bitmap.createScaledBitmap(waves,48,27,true);
                    diffuse=Bitmap.createScaledBitmap(small,480,270,true);
                }
                shader=new RuntimeShader(wasSoft?PROGRAM.replace("lens*15.0","lens*5.0").replace("0.085*q","0.035*q").replace("0.03,0.065,0.09","0.055,0.052,0.047"):PROGRAM);
                BitmapShader input=new BitmapShader(wasSoft?diffuse:waves,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
                input.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
                shader.setInputShader("waves",input);
                paint.setShader(shader);
            }
            owner.getLocationInWindow(loc);
            float sx=480f/root.getWidth(),sy=270f/root.getHeight();
            shader.setFloatUniform("origin",(loc[0]+x*units)*sx,(loc[1]+y*units)*sy);
            shader.setFloatUniform("scale",sx*units,sy*units);
            shader.setFloatUniform("extent",width,height);
            shader.setFloatUniform("radius",radius);
            c.save();c.translate(x,y);c.drawRoundRect(0,0,width,height,radius,radius,paint);c.restore();
        }catch(RuntimeException e){failed=true;android.util.Log.w("WaveLens","Using tint only",e);}
    }
}
