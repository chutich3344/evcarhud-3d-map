package com.evcarhud.map3d.pure;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** R27 Lab: minimal binary glTF 2.0 writer (positions, normals, uint32 indices, PBR factors), so meshes
 *  built at runtime from HERE route geometry render through Filament gltfio's PBR ubershaders. */
final class Glb {
    final ByteArrayOutputStream bin=new ByteArrayOutputStream();
    final List<String> views=new ArrayList<>(),accessors=new ArrayList<>(),meshes=new ArrayList<>(),materials=new ArrayList<>();

    /** baseColor linear RGB, metallic, roughness, emissive linear RGB. Returns the material index. */
    int material(double r,double g,double b,double metallic,double roughness,double er,double eg,double eb){
        materials.add(String.format(Locale.US,"{\"pbrMetallicRoughness\":{\"baseColorFactor\":[%.4f,%.4f,%.4f,1],\"metallicFactor\":%.3f,\"roughnessFactor\":%.3f},"
            +"\"emissiveFactor\":[%.4f,%.4f,%.4f],\"doubleSided\":true}",r,g,b,metallic,roughness,er,eg,eb));
        return materials.size()-1;
    }
    int view(byte[] data){
        while(bin.size()%4!=0)bin.write(0);
        views.add("{\"buffer\":0,\"byteOffset\":"+bin.size()+",\"byteLength\":"+data.length+"}");
        bin.write(data,0,data.length);
        return views.size()-1;
    }
    /** Adds one mesh; pos/nrm are xyz triples. Empty meshes are skipped (returns false). */
    boolean mesh(float[] pos,float[] nrm,int[] idx,int material){
        if(idx.length==0)return false;
        int n=pos.length/3;
        float[] min={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE},max={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
        for(int i=0;i<n;i++)for(int k=0;k<3;k++){min[k]=Math.min(min[k],pos[3*i+k]);max[k]=Math.max(max[k],pos[3*i+k]);}
        int p=view(floats(pos)),q=view(floats(nrm));
        ByteBuffer ib=ByteBuffer.allocate(idx.length*4).order(ByteOrder.LITTLE_ENDIAN);for(int v:idx)ib.putInt(v);
        int r=view(ib.array());
        accessors.add(String.format(Locale.US,"{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\",\"min\":[%f,%f,%f],\"max\":[%f,%f,%f]}",p,n,min[0],min[1],min[2],max[0],max[1],max[2]));
        accessors.add(String.format(Locale.US,"{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\"}",q,n));
        accessors.add(String.format(Locale.US,"{\"bufferView\":%d,\"componentType\":5125,\"count\":%d,\"type\":\"SCALAR\"}",r,idx.length));
        int a=accessors.size()-3;
        meshes.add(String.format(Locale.US,"{\"primitives\":[{\"attributes\":{\"POSITION\":%d,\"NORMAL\":%d},\"indices\":%d,\"material\":%d}]}",a,a+1,a+2,material));
        return true;
    }
    static byte[] floats(float[] f){
        ByteBuffer b=ByteBuffer.allocate(f.length*4).order(ByteOrder.LITTLE_ENDIAN);for(float v:f)b.putFloat(v);return b.array();
    }
    /** Direct buffer for AssetLoader.createAsset. Null when no mesh was added. */
    ByteBuffer build(){
        if(meshes.isEmpty())return null;
        while(bin.size()%4!=0)bin.write(0);
        StringBuilder nodes=new StringBuilder(),list=new StringBuilder();
        for(int i=0;i<meshes.size();i++){if(i>0){nodes.append(',');list.append(',');}nodes.append("{\"mesh\":").append(i).append('}');list.append(i);}
        String json="{\"asset\":{\"version\":\"2.0\",\"generator\":\"EVCarHUD R27 Lab\"},\"scene\":0,\"scenes\":[{\"nodes\":["+list+"]}],\"nodes\":["+nodes
            +"],\"meshes\":["+String.join(",",meshes)+"],\"materials\":["+String.join(",",materials)+"],\"buffers\":[{\"byteLength\":"+bin.size()
            +"}],\"bufferViews\":["+String.join(",",views)+"],\"accessors\":["+String.join(",",accessors)+"]}";
        byte[] j=json.getBytes(StandardCharsets.UTF_8);
        int jl=(j.length+3)/4*4;
        byte[] b=bin.toByteArray();
        ByteBuffer out=ByteBuffer.allocateDirect(12+8+jl+8+b.length).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(0x46546C67).putInt(2).putInt(12+8+jl+8+b.length);
        out.putInt(jl).putInt(0x4E4F534A).put(j);for(int i=j.length;i<jl;i++)out.put((byte)' ');
        out.putInt(b.length).putInt(0x004E4942).put(b);
        out.flip();
        return out;
    }

    /** Collects quads lying flat at height y (normal +Y). */
    static final class Strip {
        final List<float[]> quads=new ArrayList<>();
        void quad(double ax,double az,double bx,double bz,double cx,double cz,double dx,double dz,double y){
            quads.add(new float[]{(float)ax,(float)y,(float)az,(float)bx,(float)y,(float)bz,(float)cx,(float)y,(float)cz,(float)dx,(float)y,(float)dz});
        }
        boolean addTo(Glb g,int material){
            int n=quads.size();
            float[] pos=new float[n*12],nrm=new float[n*12];int[] idx=new int[n*6];
            for(int i=0;i<n;i++){
                System.arraycopy(quads.get(i),0,pos,i*12,12);
                for(int k=0;k<4;k++)nrm[i*12+k*3+1]=1;
                int v=i*4;int[] t={v,v+1,v+2,v,v+2,v+3};System.arraycopy(t,0,idx,i*6,6);
            }
            return g.mesh(pos,nrm,idx,material);
        }
    }
}
