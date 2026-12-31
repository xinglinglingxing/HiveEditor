package hive;

import java.util.*;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.JsePlatform;

/** Modelo, execucao do preview e geracao de codigo (sem interface grafica). */
public final class Core {
    public static final String[] TOOLS = {"Block", "Spike", "Saw", "Coin", "Orb", "Pad", "Portal"};

    public static final class Item {
        public final String kind, type;
        public final double x, y;
        public final int color; // ARGB; 0 = cor padrao
        public Item(String kind, double x, double y, String type, int color) {
            this.kind = kind; this.x = x; this.y = y; this.type = type; this.color = color;
        }
    }

    public static final class Result {
        public final List<Item> items = new ArrayList<>();
        public String error = "";
    }

    public static boolean typed(String kind) {
        return kind.equals("Orb") || kind.equals("Pad") || kind.equals("Portal");
    }

    public static String defaultType(String kind) {
        return kind.equals("Portal") ? "Ship" : typed(kind) ? "Yellow" : "";
    }

    public static int color(Item i) {
        if (i.color != 0) return i.color;
        switch (i.kind) {
            case "Block": return 0xff4aa3ff;
            case "Spike": return 0xffff5c5c;
            case "Saw": return 0xffbbbbbb;
            case "Coin": return 0xffffd700;
            case "Orb": return 0xffffb000;
            case "Pad": return 0xffff66cc;
            case "Portal": return 0xff7dff7d;
            case "Event": return 0x66ffffff;
            default: return 0xff999999;
        }
    }

    public static String template() {
        return "local level = Hive.Level.new(\"Meu Nivel\")\nlevel.Mode = \"Cube\"\nlevel.Speed = 1\n\n"
             + "Block.fill(0, 0, 20, 0)\nSpike.new(8, 1)\n\nlevel:Export(\"meu-nivel.gdlvl\")\n";
    }

    public static String generate(String name, Collection<Item> items) {
        String n = name.replaceAll("[\"\\\\\\r\\n]", "");
        StringBuilder s = new StringBuilder("local level = Hive.Level.new(\"" + n
                + "\")\nlevel.Mode = \"Cube\"\nlevel.Speed = 1\n\n");
        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.<Item>comparingDouble(i -> i.x).thenComparingDouble(i -> i.y));
        for (Item i : sorted) {
            s.append(i.kind).append(".new(");
            if (typed(i.kind)) s.append('"').append(i.type.replaceAll("[\"\\\\\\r\\n]", "")).append("\", ");
            s.append((int) i.x).append(", ").append((int) i.y).append(")\n");
        }
        return s.append("\nlevel:Export(\"").append(n).append(".gdlvl\")\n").toString();
    }

    public static Result run(String code) {
        Result r = new Result();
        try {
            Globals g = JsePlatform.debugGlobals();
            LuaValue user = g.load(code, "nivel");
            String out = g.load(API, "api").call(user).tojstring();
            String[] lines = out.split("\n", -1);
            r.error = lines[0];
            for (int k = 1; k < lines.length; k++) {
                String[] f = lines[k].split("\t", -1);
                r.items.add(new Item(f[0], Double.parseDouble(f[1]), Double.parseDouble(f[2]), f[4],
                        f[3].isEmpty() ? 0 : 0xff000000 | Integer.parseInt(f[3])));
            }
        } catch (LuaError | NumberFormatException e) {
            r.error = String.valueOf(e.getMessage());
        }
        return r;
    }

    private static final String API = String.join("\n",
        "local out, D = {}, {}",
        "setmetatable(D,{__index=function() return D end,__call=function() return D end})",
        "local function stub(t) return setmetatable(t or {},{__index=function() return D end}) end",
        "local function add(k,x,y,t) assert(#out<20000,'objetos demais') local o=stub{k=k,x=tonumber(x) or 0,y=tonumber(y) or 0,t=t} out[#out+1]=o return o end",
        "local function simple(k) return {new=function(x,y) return add(k,x,y) end} end",
        "local function typed(k) return {new=function(t,x,y) return add(k,x,y,t) end} end",
        "Block=simple('Block') Spike=simple('Spike') Saw=simple('Saw') Coin=simple('Coin')",
        "Orb=typed('Orb') Pad=typed('Pad') Portal=typed('Portal') Object=typed('Object') Text={new=function(t,x,y) return add('Text',x,y,t) end}",
        "Portal.Speed=function(s,x,y) return add('Portal',x,y,s) end",
        "Block.fill=function(a,b,c,d) for x=a,c or a do for y=b,d or b do add('Block',x,y) end end return D end",
        "Color=stub{new=function(r,g,b) return {r,g,b} end}",
        "Group={new=function() return stub{Add=function() end} end}",
        "Hive={Level={new=function() return stub{At=function(_,x) if type(x)=='number' then add('Event',x,0) end end,Export=function() end} end}}",
        "local hook=debug.sethook",
        "luajava,require,package,io,os,load,loadfile,dofile,debug=nil",
        "hook(function() error('loop muito longo',2) end,'',5000000)",
        "local ok,err=pcall((...))",
        "hook()",
        "local r={ok and '' or (tostring(err):gsub('%s',' '))}",
        "local function byte(v) return math.max(0,math.min(255,math.floor(tonumber(v) or 0))) end",
        "for _,o in ipairs(out) do",
        "  local c=o.Color",
        "  c=type(c)=='table' and type(c[1])=='number' and tostring(byte(c[1])*65536+byte(c[2])*256+byte(c[3])) or ''",
        "  r[#r+1]=table.concat({o.k,o.x,o.y,c,(tostring(o.t or ''):gsub('%s',' '))},'\\t')",
        "end",
        "return table.concat(r,'\\n')");
}
