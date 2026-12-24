package dev.astrax.core;
public final class Layout {
 private final float initialX,initialY;
 private float x,y,scale=1;
 public Layout(float x,float y){initialX=x;initialY=y;this.x=x;this.y=y;}
 public float x(){return x;} public float y(){return y;} public float scale(){return scale;}
 public void set(float x,float y,float scale){
  if(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(scale)){
   this.x=Math.max(0,Math.min(1,x)); this.y=Math.max(0,Math.min(1,y)); this.scale=Math.max(.5f,Math.min(3,scale));
  }
 }
 public void reset(){set(initialX,initialY,1);}
 public static float snap(float value,float target,float tolerance){return Math.abs(value-target)<=tolerance?target:value;}
}
