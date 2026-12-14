package com.evcarhud.map3d.fila;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;
import com.google.android.filament.*;
import com.google.android.filament.gltfio.*;
import java.io.*;
import java.nio.*;

/**
 * R16: offline PBR bake of the follow-camera SUV with Google Filament.
 * Output matches SuvProjection exactly: orthographic, 76 px/m at 256 px (152 px/m at 512),
 * car origin at (128,194) of 256, viewer behind and 20 degrees above. The main app loads the
 * 512 px PNGs as its 2x supersampled body layer and keeps its own contact shadow and night halo,
 * so it gains PBR materials, MSAA and studio reflections with no renderer at run time.
 */
final class Bake {
    static final String TAG="EVFila";
    static final int OUT=512,R=1024;
    static final double ANGLE=Math.toRadians(20),SIN=Math.sin(ANGLE),COS=Math.cos(ANGLE);

    static void run(Context context,File dir) throws IOException {
        Engine engine=Engine.create();
        Renderer renderer=engine.createRenderer();
        Scene scene=engine.createScene();
        View view=engine.createView();
        Camera camera=engine.createCamera(EntityManager.get().create());
        view.setScene(scene);view.setCamera(camera);view.setViewport(new Viewport(0,0,R,R));
        view.setBlendMode(View.BlendMode.TRANSLUCENT);
        // Khronos PBR Neutral keeps lamp and paint hues (ACES turned the brake lights salmon).
        view.setColorGrading(new ColorGrading.Builder().toneMapper(new ToneMapper.PBRNeutralToneMapper()).build(engine));
        View.MultiSampleAntiAliasingOptions msaa=new View.MultiSampleAntiAliasingOptions();msaa.enabled=true;msaa.sampleCount=4;
        view.setMultiSampleAntiAliasingOptions(msaa);
        View.AmbientOcclusionOptions ao=view.getAmbientOcclusionOptions();ao.enabled=true;ao.radius=.35f;ao.intensity=1.2f;
        view.setAmbientOcclusionOptions(ao);
        Renderer.ClearOptions clear=new Renderer.ClearOptions();clear.clear=true;clear.clearColor=new double[]{0,0,0,0};
        renderer.setClearOptions(clear);
        SwapChain chain=engine.createSwapChain(R,R,SwapChainFlags.CONFIG_TRANSPARENT|SwapChainFlags.CONFIG_READABLE);
        camera.setProjection(Camera.Projection.ORTHO,-128/76.,128/76.,-62/76.,194/76.,1,80);
        camera.lookAt(0,30*SIN,-30*COS, 0,0,0, 0,COS,SIN);

        AssetLoader loader=new AssetLoader(engine,new UbershaderProvider(engine),EntityManager.get());
        ResourceLoader resources=new ResourceLoader(engine);
        FilamentAsset asset;
        try(InputStream in=context.getAssets().open("touring.glb")){
            byte[] b=in.readAllBytes();ByteBuffer buf=ByteBuffer.allocateDirect(b.length).order(ByteOrder.nativeOrder());buf.put(b).flip();
            asset=loader.createAsset(buf);resources.loadResources(asset);asset.releaseSourceData();
        }
        scene.addEntities(asset.getEntities());
        Texture sky=studio(engine);
        String[] names={"day","night"};
        for(int v=0;v<2;v++){
            boolean night=v==1;
            int sun=EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(night?.78f:1f,night?.86f:.97f,night?1f:.92f).intensity(night?52000f:95000f)
                // Same key direction as SuvProjection.LIGHT (side,forward,up)=(-.42,-.52,.75), pointing down.
                .direction(.42f,-.75f,.52f).castShadows(true).build(engine,sun);
            scene.addEntity(sun);
            IndirectLight ibl=new IndirectLight.Builder().reflections(sky).intensity(night?14000f:30000f).build(engine);
            scene.setIndirectLight(ibl);
            ByteBuffer pixels=ByteBuffer.allocateDirect(R*R*4).order(ByteOrder.nativeOrder());
            for(int f=0;f<3;f++){
                // A few frames let temporal effects settle; read back only the last.
                if(renderer.beginFrame(chain,0)){
                    renderer.render(view);
                    if(f==2)renderer.readPixels(0,0,R,R,new Texture.PixelBufferDescriptor(pixels,Texture.Format.RGBA,Texture.Type.UBYTE));
                    renderer.endFrame();
                }
                engine.flushAndWait();
            }
            File out=new File(dir,"suv_pbr_"+names[v]+".png");
            try(OutputStream o=new FileOutputStream(out)){downsample(pixels).compress(Bitmap.CompressFormat.PNG,100,o);}
            Log.i(TAG,"bake "+out+" bytes="+out.length());
            scene.remove(sun);engine.destroyEntity(sun);scene.setIndirectLight(null);engine.destroyIndirectLight(ibl);
        }
        loader.destroyAsset(asset);loader.destroy();resources.destroy();engine.destroyTexture(sky);
        engine.destroySwapChain(chain);engine.destroyRenderer(renderer);engine.destroyView(view);engine.destroyScene(scene);
        engine.destroyCameraComponent(camera.getEntity());engine.destroy();
    }

    /** 1024 premultiplied, top-down (offscreen readPixels) → 512 straight alpha, top-down (2x2 box). */
    static Bitmap downsample(ByteBuffer p){
        int[] out=new int[OUT*OUT];
        for(int j=0;j<OUT;j++)for(int i=0;i<OUT;i++){
            double a=0,r=0,g=0,b=0;
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){
                int y=j*2+dy,x=i*2+dx,k=(y*R+x)*4;
                r+=p.get(k)&255;g+=p.get(k+1)&255;b+=p.get(k+2)&255;a+=p.get(k+3)&255;
            }
            if(a<=0)continue;
            out[j*OUT+i]=clamp(a/4)<<24|clamp(r*255/a)<<16|clamp(g*255/a)<<8|clamp(b*255/a);
        }
        return Bitmap.createBitmap(out,OUT,OUT,Bitmap.Config.ARGB_8888);
    }
    static int clamp(double v){return (int)Math.max(0,Math.min(255,Math.round(v)));}

    /** Studio sky: cool zenith, bright horizon, a long overhead softbox and a dark asphalt ground. */
    static float[] env(double x,double y,double z){
        double r,g,b;
        if(y>=0){
            double t=Math.pow(y,.6);
            r=1.05*(1-t)+.52*t;g=1.08*(1-t)+.66*t;b=1.12*(1-t)+.92*t;
            // Softbox stripe along the car's long axis gives the paint its highlight line.
            if(y>.55&&Math.abs(x)<.22){r+=2.2;g+=2.2;b+=2.2;}
        }else{
            double t=Math.min(1,-y*3);
            r=.55*(1-t)+.16*t;g=.57*(1-t)+.17*t;b=.6*(1-t)+.19*t;
        }
        return new float[]{(float)r,(float)g,(float)b};
    }

    static Texture studio(Engine engine){
        int size=128,levels=8;
        Texture t=new Texture.Builder().width(size).height(size).levels(levels)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP).format(Texture.InternalFormat.RGBA16F)
            .usage(Texture.Usage.DEFAULT|Texture.Usage.GEN_MIPMAPPABLE).build(engine);
        // Filament 1.74 rejects explicit cubemap levels > 0; upload level 0 and let the GPU box-filter the chain.
        for(int level=0;level<1;level++){
            int s=size>>level,face=s*s*8;
            ByteBuffer buf=ByteBuffer.allocateDirect(face*6).order(ByteOrder.nativeOrder());
            // Rougher levels average a wider cone: blur by supersampling around each texel.
            int taps=level==0?1:5;double spread=level*.09;
            for(int f=0;f<6;f++)for(int j=0;j<s;j++)for(int i=0;i<s;i++){
                double u=2*(i+.5)/s-1,v=2*(j+.5)/s-1;
                double[] d=dir(f,u,v);
                float[] c=new float[3];int n=0;
                for(int a=0;a<taps;a++)for(int bb=0;bb<taps;bb++){
                    double ox=taps==1?0:(a/(taps-1.)-.5)*2*spread,oy=taps==1?0:(bb/(taps-1.)-.5)*2*spread;
                    double[] e=norm(d[0]+ox,d[1]+oy,d[2]+(ox-oy)*.5);
                    float[] k=env(e[0],e[1],e[2]);c[0]+=k[0];c[1]+=k[1];c[2]+=k[2];n++;
                }
                for(int k=0;k<3;k++)buf.putShort(half(c[k]/n));
                buf.putShort(half(1));
            }
            buf.flip();
            // Faces are uploaded as six consecutive layers.
            t.setImage(engine,level,0,0,0,s,s,6,new Texture.PixelBufferDescriptor(buf,Texture.Format.RGBA,Texture.Type.HALF));
        }
        t.generateMipmaps(engine);
        return t;
    }
    /** OpenGL cube face convention (+X,-X,+Y,-Y,+Z,-Z), v grows downwards. */
    static double[] dir(int f,double u,double v){
        switch(f){
            case 0:return norm(1,-v,-u);
            case 1:return norm(-1,-v,u);
            case 2:return norm(u,1,v);
            case 3:return norm(u,-1,-v);
            case 4:return norm(u,-v,1);
            default:return norm(-u,-v,-1);
        }
    }
    static double[] norm(double x,double y,double z){double l=Math.sqrt(x*x+y*y+z*z);return new double[]{x/l,y/l,z/l};}
    static short half(float f){
        int b=Float.floatToIntBits(f),s=(b>>>16)&0x8000,e=((b>>>23)&0xff)-127+15,m=b&0x7fffff;
        if(e<=0)return (short)s;
        if(e>=31)return (short)(s|0x7c00);
        return (short)(s|e<<10|m>>>13);
    }
}
