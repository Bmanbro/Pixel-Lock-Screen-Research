package dev.prism.lockstudio;

import android.graphics.Rect;
import java.util.ArrayList;
import java.util.List;

/** Ephemeral visual data only. Never persisted, logged or used to perform native actions. */
final class ControlSkinState {
    static final class Item {
        final String kind, text;
        final Rect bounds;
        Item(String kind, String text, Rect bounds) { this.kind=kind; this.text=text; this.bounds=new Rect(bounds); }
    }
    final List<Item> items=new ArrayList<>();
    boolean lockscreen, blocked;
    int nodes;
    boolean usable() { return lockscreen && !blocked && !items.isEmpty(); }
    static boolean sameVisuals(ControlSkinState a,ControlSkinState b) {
        if(a==b)return true;
        if(a==null || b==null || a.items.size()!=b.items.size())return false;
        for(int i=0;i<a.items.size();i++) {
            Item x=a.items.get(i),y=b.items.get(i);
            if(!x.kind.equals(y.kind) || !x.text.equals(y.text) || !x.bounds.equals(y.bounds))return false;
        }
        return true;
    }
}
