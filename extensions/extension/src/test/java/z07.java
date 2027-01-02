import java.util.ArrayList;
import java.util.List;

/** Locket 2.6.2 GroupConversationState shape used by the delete-for-me filter. */
public final class z07 {
    public final Object a;
    public final List b;
    public final boolean c;
    public final boolean d;
    public final Object e;

    public z07(Object a, List b, boolean c, boolean d, Object e) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.e = e;
    }

    public static z07 a(z07 state, Object a, ArrayList b, Object e, Object f, boolean g, boolean h, int mask) {
        return new z07(
                a != null ? a : state.a,
                b != null ? b : state.b,
                state.c,
                state.d,
                e != null ? e : state.e);
    }
}
