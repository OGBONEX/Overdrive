package dev.astrax.core;
import java.util.*;
public final class ModuleRegistry {
 private int accent=0x368BFF;
 public int accent(){return accent;}
 public void setAccent(int rgb){accent=rgb & 0xFFFFFF;}
 private final List<Module> modules=new ArrayList<>();
 public static ModuleRegistry defaults(){
  ModuleRegistry r=new ModuleRegistry();
  r.modules.add(new Module("fps","FPS","HUD","Shows your current frame rate.",true,true,.02f,.04f));
  r.modules.add(new Module("coordinates","Coordinates","HUD","Shows your position.",true,true,.02f,.09f));
  r.modules.add(new Module("cps","CPS","HUD","Shows left and right clicks per second.",true,false,.02f,.14f));
  r.modules.add(new Module("keystrokes","Keystrokes","HUD","Shows movement key states.",true,false,.02f,.19f));
  r.modules.add(new Module("shulker","Shulker Tooltip","Utility","Lists contents of shulker boxes in tooltips.",false,false,0,0));
  return r;
 }
 public List<Module> all(){return Collections.unmodifiableList(modules);}
 public void resetHud(){for(Module m:modules)m.layout().reset();}
}
