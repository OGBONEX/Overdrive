package dev.astrax.core;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;
public final class Config {
 public static void save(Path path,ModuleRegistry registry)throws IOException{
  Properties p=new Properties();
  p.setProperty("theme.accent",Integer.toString(registry.accent()));
  for(Module m:registry.all()){
   String k=m.id+"."; Layout l=m.layout();
   p.setProperty(k+"enabled",Boolean.toString(m.enabled()));
   p.setProperty(k+"x",Float.toString(l.x()));p.setProperty(k+"y",Float.toString(l.y()));p.setProperty(k+"scale",Float.toString(l.scale()));
  }
  Files.createDirectories(path.toAbsolutePath().getParent());
  try(OutputStream out=Files.newOutputStream(path)){p.store(out,"AstraX settings");}
 }
 public static void load(Path path,ModuleRegistry registry)throws IOException{
  if(!Files.exists(path))return;
  Properties p=new Properties();try(InputStream in=Files.newInputStream(path)){p.load(in);}
  try{registry.setAccent(Integer.parseInt(p.getProperty("theme.accent",Integer.toString(registry.accent()))));}catch(NumberFormatException ignored){}
  for(Module m:registry.all()){
   String k=m.id+".";Layout l=m.layout();
   m.setEnabled(Boolean.parseBoolean(p.getProperty(k+"enabled",Boolean.toString(m.enabled()))));
   try{l.set(Float.parseFloat(p.getProperty(k+"x",Float.toString(l.x()))),Float.parseFloat(p.getProperty(k+"y",Float.toString(l.y()))),Float.parseFloat(p.getProperty(k+"scale",Float.toString(l.scale()))));}catch(NumberFormatException ignored){}
  }
 }
}
