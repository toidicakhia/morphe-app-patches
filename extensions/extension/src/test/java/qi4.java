/** Locket 2.6.2 DirectScreenState shape used by the persistent draft restore hook. */
public final class qi4 {
    public Object a;
    public String b;
    public Object c;
    public boolean d;
    public Object e;
    public boolean f;
    public boolean g;
    public boolean h;
    public boolean i;
    public Object j;
    public String k;
    public boolean l;
    public boolean m;
    public String n;
    public String o;
    public Object p;
    public Object q;
    public Object r;
    public Object s;

    public qi4(Object a, String b, Object c, boolean d, Object e, boolean f, boolean g, boolean h, boolean i,
            Object j, String k, boolean l, boolean m, String n, String o, Object p, Object q, Object r,
            Object s) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.e = e;
        this.f = f;
        this.g = g;
        this.h = h;
        this.i = i;
        this.j = j;
        this.k = k;
        this.l = l;
        this.m = m;
        this.n = n;
        this.o = o;
        this.p = p;
        this.q = q;
        this.r = r;
        this.s = s;
    }

    public static qi4 a(qi4 self, Object a, String b, Object c, boolean d, Object e, boolean f, boolean g,
            boolean h, boolean i, Object j, String k, boolean l, boolean m, String n, String o, Object p,
            Object q, Object r, Object s, int mask) {
        return new qi4(
                (mask & 1) != 0 ? self.a : a,
                (mask & 2) != 0 ? self.b : b,
                (mask & 4) != 0 ? self.c : c,
                (mask & 8) != 0 ? self.d : d,
                (mask & 16) != 0 ? self.e : e,
                (mask & 32) != 0 ? self.f : f,
                (mask & 64) != 0 ? self.g : g,
                (mask & 128) != 0 ? self.h : h,
                (mask & 256) != 0 ? self.i : i,
                (mask & 512) != 0 ? self.j : j,
                (mask & 1024) != 0 ? self.k : k,
                (mask & 2048) != 0 ? self.l : l,
                (mask & 4096) != 0 ? self.m : m,
                (mask & 8192) != 0 ? self.n : n,
                (mask & 16384) != 0 ? self.o : o,
                (mask & 32768) != 0 ? self.p : p,
                (mask & 65536) != 0 ? self.q : q,
                (mask & 131072) != 0 ? self.r : r,
                (mask & 262144) != 0 ? self.s : s);
    }
}
