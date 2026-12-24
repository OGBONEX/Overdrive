package dev.astrax.client;

import dev.astrax.core.Module;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class AstraScreen extends Screen {
    private final int page; // 0 home, 1 browser, 2 editor
    private Module selected, dragging;
    private int left, top, panelWidth, panelHeight;
    private float offsetX, offsetY;
    private boolean resizing;
    private int colorChannel = -1;
    private int accent() { return 0xFF000000 | AstraX.MODULES.accent(); }
    private void setChannel(int channel, double mouseX) {
        int value = (int)Math.round(Math.max(0, Math.min(1, (mouseX-left-40)/(panelWidth-80.0))) * 255);
        int shift = (2-channel)*8;
        AstraX.MODULES.setAccent((AstraX.MODULES.accent() & ~(255 << shift)) | (value << shift));
    }
    public AstraScreen(int page) { super(Text.literal("AstraX")); this.page = page; }
    @Override public boolean shouldPause() { return false; }
    private void box(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x,y,x+w,y+h,color);
    }
    private void label(DrawContext c, String s, int x, int y, int color) {
        c.drawTextWithShadow(textRenderer,s,x,y,color);
    }
    private void button(DrawContext c, String s, int x, int y, int w, int h, int mx, int my) {
        boolean hover = mx >= x && mx < x+w && my >= y && my < y+h;
        box(c,x,y,w,h,hover?accent():0xFF242F43);
        label(c,s,x+10,y+(h-8)/2,0xFFFFFFFF);
    }
    private boolean hit(double mx,double my,int x,int y,int w,int h) {
        return mx>=x && mx<x+w && my>=y && my<y+h;
    }
    @Override public void render(DrawContext c,int mx,int my,float delta) {
        panelWidth=Math.min(360,this.width-20); panelHeight=page==1?250:page==2?48:page==3?190:176;
        left=(this.width-panelWidth)/2; top=page==2?8:(this.height-panelHeight)/2;
        if(page==2) {
            for(Module m:AstraX.MODULES.all()) if(m.hud && m.enabled()) {
                String s=AstraX.label(m); if(s==null) continue;
                AstraX.drawHud(c,m,s,true);
                int x=(int)(m.layout().x()*this.width), y=(int)(m.layout().y()*this.height);
                int w=(int)(AstraX.hudWidth(s)*m.layout().scale()), h=(int)(19*m.layout().scale());
                box(c,x,y,w,1,accent()); box(c,x+w-4,y+h-4,4,4,accent());
            }
        } else box(c,0,0,this.width,this.height,0x990A0E17);
        box(c,left,top,panelWidth,panelHeight,0xF0161C29);
        box(c,left,top,panelWidth,2,accent());
        label(c,page==0?"AstraX":page==1?"Browse Modules":page==2?"HUD Editor":"Theme Color",left+12,top+10,0xFF72ACFF);
        if(page==0) {
            button(c,"Browse Modules",left+12,top+36,panelWidth-24,36,mx,my);
            button(c,"HUD Editor",left+12,top+80,panelWidth-24,36,mx,my);
            button(c,"Theme Color",left+12,top+124,panelWidth-24,36,mx,my);
        } else if(page==1) {
            int y=top+32;
            for(Module m:AstraX.MODULES.all()) {
                if(y+22>top+panelHeight-28) break;
                button(c,m.name+"  ["+m.category+"]",left+10,y,panelWidth-20,21,mx,my);
                label(c,m.enabled()?"ON":"OFF",left+panelWidth-42,y+6,m.enabled()?0xFF65D99B:0xFFB3B8C3);
                y+=25;
            }
            if(selected!=null) label(c,selected.description,left+12,top+panelHeight-20,0xFFB3C5DD);
        } else if(page==3) {
            int rgb=AstraX.MODULES.accent();
            String[] names={"Red","Green","Blue"};
            for(int i=0;i<3;i++) {
                int y=top+40+i*36, v=(rgb >> ((2-i)*8)) & 255;
                label(c,names[i],left+12,y+5,0xFFFFFFFF);
                box(c,left+40,y+3,panelWidth-80,10,0xFF303A4A);
                box(c,left+40,y+3,(panelWidth-80)*v/255,10,accent());
                label(c,Integer.toString(v),left+panelWidth-32,y+5,0xFFFFFFFF);
            }
            button(c,"Reset blue",left+12,top+150,100,26,mx,my);
        } else {
            button(c,"Reset HUD",left+panelWidth-88,top+8,80,28,mx,my);
            label(c,"Drag to move, right-drag to resize",left+8,top+26,0xFFB3C5DD);
        }
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(page==0 && button==0) {
            if(hit(mx,my,left+12,top+36,panelWidth-24,36)) { client.setScreen(new AstraScreen(1)); return true; }
            if(hit(mx,my,left+12,top+80,panelWidth-24,36)) { client.setScreen(new AstraScreen(2)); return true; }
            if(hit(mx,my,left+12,top+124,panelWidth-24,36)) { client.setScreen(new AstraScreen(3)); return true; }
        } else if(page==1 && button==0) {
            int y=top+32;
            for(Module m:AstraX.MODULES.all()) {
                if(y+22>top+panelHeight-28) break;
                if(hit(mx,my,left+10,y,panelWidth-20,21)) {
                    selected=m; m.setEnabled(!m.enabled()); AstraX.save(); return true;
                }
                y+=25;
            }
        } else if(page==3 && button==0) {
            if(hit(mx,my,left+12,top+150,100,26)) { AstraX.MODULES.setAccent(0x368BFF); AstraX.save(); return true; }
            for(int i=0;i<3;i++) if(hit(mx,my,left+36,top+36+i*36,panelWidth-72,22)) {
                colorChannel=i; setChannel(i,mx); return true;
            }
        } else if(page==2) {
            if(button==0 && hit(mx,my,left+panelWidth-88,top+8,80,28)) {
                AstraX.MODULES.resetHud(); AstraX.save(); return true;
            }
            for(Module m:AstraX.MODULES.all()) if(m.hud && m.enabled()) {
                String s=AstraX.label(m); if(s==null) continue;
                float x=m.layout().x()*this.width, y=m.layout().y()*this.height;
                if(hit(mx,my,(int)x,(int)y,(int)(AstraX.hudWidth(s)*m.layout().scale()),(int)(19*m.layout().scale()))) {
                    if(button!=0 && button!=1) return false;
                    dragging=m; resizing=button==1; offsetX=(float)mx-x; offsetY=(float)my-y; return true;
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if(colorChannel>=0) { setChannel(colorChannel,mx); return true; }
        if(dragging==null) return super.mouseDragged(mx,my,button,dx,dy);
        var l=dragging.layout();
        if(resizing) l.set(l.x(),l.y(),l.scale()+(float)dx/100f);
        else {
            float x=(float)(mx-offsetX)/this.width, y=(float)(my-offsetY)/this.height;
            x=dev.astrax.core.Layout.snap(x,0,0.015f); y=dev.astrax.core.Layout.snap(y,0,0.015f);
            x=dev.astrax.core.Layout.snap(x,0.5f,0.015f); y=dev.astrax.core.Layout.snap(y,0.5f,0.015f);
            l.set(x,y,l.scale());
        }
        return true;
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {
        if(colorChannel>=0) { colorChannel=-1; AstraX.save(); return true; }
        if(dragging!=null) { dragging=null; AstraX.save(); return true; }
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==GLFW.GLFW_KEY_ESCAPE || key==GLFW.GLFW_KEY_RIGHT_SHIFT) {
            if(page==0) close(); else client.setScreen(new AstraScreen(0));
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
}
