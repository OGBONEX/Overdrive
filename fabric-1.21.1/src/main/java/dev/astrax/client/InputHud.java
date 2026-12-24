package dev.astrax.client;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayDeque;
public final class InputHud {
 private static final ArrayDeque<Long> left=new ArrayDeque<>(), right=new ArrayDeque<>();
 private static boolean wasLeft,wasRight;
 public static void tick(MinecraftClient c){
  long now=System.nanoTime();
  boolean active=c.player!=null && c.currentScreen==null && c.isWindowFocused();
  long w=c.getWindow().getHandle();
  boolean l=active && GLFW.glfwGetMouseButton(w,0)==GLFW.GLFW_PRESS;
  boolean r=active && GLFW.glfwGetMouseButton(w,1)==GLFW.GLFW_PRESS;
  if(l&&!wasLeft)left.add(now); if(r&&!wasRight)right.add(now);
  wasLeft=l;wasRight=r;
  while(!left.isEmpty()&&now-left.peek()>1000000000L)left.remove();
  while(!right.isEmpty()&&now-right.peek()>1000000000L)right.remove();
  if(!active){left.clear();right.clear();}
 }
 public static String cps(){return left.size()+" | "+right.size()+" CPS";}
 public static String keys(MinecraftClient c){
  var o=c.options;
  return (o.forwardKey.isPressed()?"[W]":" W ")+" "+(o.leftKey.isPressed()?"[A]":" A ")+" "+(o.backKey.isPressed()?"[S]":" S ")+" "+(o.rightKey.isPressed()?"[D]":" D ");
 }
}
