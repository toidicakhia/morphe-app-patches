package me.toidicakhia.extension.locket.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.os.SystemClock;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function2;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.settings.LocketPreferences;

public final class LocketPin {
    private static final String OWNER = "widget_pin_owner";
    private static final String MOMENT = "widget_pin_moment";
    private static final String SHARE_PIN = "locket-extra-widget-pin:";
    private static volatile Object repository;

    private LocketPin() {}

    public static void bind(Object stockRepository) {
        repository = stockRepository;
    }

    static boolean canRender(String owner, String account, String moment, boolean general) {
        return general && owner != null && owner.equals(account) && moment != null && !moment.isEmpty()
                && !moment.contains("/") && !moment.equals(".") && !moment.equals("..");
    }

    public static Object shareTile(Object moment, List<?> actions, List<?> displayed) {
        PinAction pin = pinAction(moment);
        if (pin == null) return null;
        try {
            for (Object tile : actions) if (pin.label.equals(shareLabel(null, tile))) return tile;
            for (Object tile : displayed) if (pin.label.equals(shareLabel(null, tile))) return tile;
            // Use the stock share tile's download icon and replace its label and click action.
            Class<?> kind = type("ip7");
            return type("kq7").getConstructor(String.class, kind, type("qg8"), boolean.class, int.class)
                    .newInstance(SHARE_PIN + pin.label, kind.getField("b").get(null), null, false, 0);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LocketLogger.e("LocketPin", "Could not add the History share action", e);
            return null;
        }
    }

    public static List<?> withShareTile(List<?> actions, Object tile) {
        if (tile != null && actions.contains(tile)) return actions;
        if (tile == null && !LocketSettings.PIN_A_LOCKET.isActive()
                && actions.stream().noneMatch(action -> shareLabel(null, action) != null)) return actions;
        List<Object> result = new ArrayList<>(actions);
        result.removeIf(action -> shareLabel(null, action) != null);
        if (tile != null) result.add(tile);
        return result;
    }

    public static Function2<Object, Object, Object> wrapShareAction(Object moment,
            Function2<Object, Object, Object> stock, Function0<?> dismiss) {
        PinAction pin = pinAction(moment);
        if (pin == null) return stock;
        return (tile, index) -> {
            if (!pin.label.equals(shareLabel(null, tile))) return stock.invoke(tile, index);
            dismiss.invoke();
            return pin.action.invoke();
        };
    }

    public static String shareLabel(String stock, Object tile) {
        try {
            String id = (String) field(tile, "a");
            if (id != null && id.startsWith(SHARE_PIN)) return id.substring(SHARE_PIN.length());
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return stock;
    }

    private static final class PinAction {
        final String label;
        final Function0<Object> action;

        PinAction(String label, Function0<Object> action) {
            this.label = label;
            this.action = action;
        }
    }

    private static PinAction pinAction(Object moment) {
        if (!LocketSettings.PIN_A_LOCKET.isActive() || moment == null) return null;
        try {
            Object repo = repository;
            Object account = activeAccount(repo);
            if (account == null) return null;
            String owner = (String) field(account, "a");
            String id = (String) field(moment, "a");
            if (!canRender(owner, owner, id, true)) return null;
            SharedPreferences prefs = LocketPreferences.get();
            if (prefs == null) return null;
            boolean pinned = canRender(prefs.getString(OWNER, null), owner, prefs.getString(MOMENT, null), true)
                    && id.equals(prefs.getString(MOMENT, null));
            Object unit = type("kotlin.Unit").getField("a").get(null);
            Function0<Object> action = () -> {
                try {
                    if (LocketSettings.PIN_A_LOCKET.isActive() && account == activeAccount(repo)) {
                        if (pinned) {
                            if (owner.equals(prefs.getString(OWNER, null)) && id.equals(prefs.getString(MOMENT, null))) {
                                clear();
                            }
                        } else {
                            prefs.edit().putString(OWNER, owner).putString(MOMENT, id).apply();
                            refresh(LocketPreferences.getAppContext());
                        }
                    }
                } catch (ReflectiveOperationException e) {
                    LocketLogger.e("LocketPin", "Could not change the widget pin", e);
                }
                return unit;
            };
            return new PinAction(pinned ? "Unpin from widget" : "Pin to widget", action);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LocketLogger.e("LocketPin", "Could not add the History action", e);
            return null;
        }
    }

    public static void clear() {
        SharedPreferences prefs = LocketPreferences.get();
        if (prefs == null || !prefs.contains(MOMENT)) return;
        prefs.edit().remove(OWNER).remove(MOMENT).apply();
        refresh(LocketPreferences.getAppContext());
    }

    public static void refresh(Context context) {
        try {
            Object repo = repository;
            if (repo != null) ((AtomicBoolean) field(field(repo, "e"), "h")).set(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LocketLogger.e("LocketPin", "Could not invalidate widget refresh", e);
        }
        LocketCustomWidget.requestWidgetRefresh(context);
    }

    public static Object widgetSnapshot(Object stock, Object widgetRepository, Object continuationFrame) {
        if (!LocketSettings.PIN_A_LOCKET.isActive() || Looper.myLooper() == Looper.getMainLooper()) return stock;
        SharedPreferences prefs = LocketPreferences.get();
        if (prefs == null) return stock;
        String id = prefs.getString(MOMENT, null);
        if (id == null) return stock;
        try {
            Object senderRepository = field(widgetRepository, "c");
            Object account = field(senderRepository, "b");
            Object repo = field(senderRepository, "c");
            String owner = (String) field(account, "a");
            // The widget renderer's continuation survives both suspension points in zug.g.
            Object caller = type("if1").getMethod("getCompletion").invoke(continuationFrame);
            if (!canRender(prefs.getString(OWNER, null), owner, id, type("gvg").isInstance(caller))
                    || account != activeAccount(repo)) return stock;
            long deadline = SystemClock.elapsedRealtime() + 5000L;
            Class<?> continuation = type("fm3");
            Class<?> accountType = type("fae");
            Object history = runStock(deadline, repo.getClass().getMethod("m", accountType, continuation), repo, account);
            Object store = field(history, "j");
            Object entries = field(store, "g");
            Object collection = entries.getClass().getMethod("F").invoke(entries);
            Object reads = field(entries, "d");
            Class<?> source = type("mqe");
            Object server = source.getField("b").get(null);
            Class<?> trace = type("qhc");
            Class<?> document = type("km4");
            Method documentById = type("lo33").getMethod("k", String.class);
            Method read = reads.getClass().getMethod("B", String.class, trace, document, source, continuation);
            Object snapshot = runStock(deadline, read, reads, "history/*/entries/*", trace.getField("d").get(null),
                    documentById.invoke(collection, id), server);
            if (!Boolean.TRUE.equals(snapshot.getClass().getMethod("b").invoke(snapshot))) return stock;

            // The stock History lookup also checks the account's deleted_moments collection.
            Class<?> firestoreType = type("com.google.firebase.firestore.FirebaseFirestore");
            Object firestore = firestoreType.getMethod("b", type("wo5"), String.class)
                    .invoke(null, field(store, "a"), "(default)");
            Object users = firestoreType.getMethod("a", String.class).invoke(firestore, "users");
            Object deleted = document.getMethod("c", String.class)
                    .invoke(documentById.invoke(users, owner), "deleted_moments");
            Object tombstone = runStock(deadline, read, reads, "users/*/deleted_moments", trace.getField("D0").get(null),
                    documentById.invoke(deleted, id), server);
            if (!Boolean.FALSE.equals(tombstone.getClass().getMethod("b").invoke(tombstone))) return stock;

            Map<?, ?> data = (Map<?, ?>) snapshot.getClass().getMethod("e").invoke(snapshot);
            Map<?, ?> still = new HashMap<>(data);
            still.remove("video_url");
            String json = type("m7f").getMethod("y", Object.class).invoke(null, still).toString();
            Class<?> decoder = type("ej");
            Object decoded = type("fjc").getMethod("a", String.class, decoder).invoke(null, json,
                    repo.getClass().getMethod("D0", accountType).invoke(repo, account));
            if (!type("km0").isInstance(decoded)) return stock;
            Object moment = field(decoded, "a");
            if (moment == null || !id.equals(field(moment, "a"))
                    || !(field(moment, "c") instanceof String thumbnail) || thumbnail.trim().isEmpty()) return stock;
            Class<?> value = type("gzg");
            if (!Boolean.TRUE.equals(field(stock, "c")) && value.isInstance(field(moment, "o"))) return stock;
            String senderId = (String) field(moment, "b");
            if (senderId == null || senderId.trim().isEmpty()) return stock;

            Class<?> baseContinuation = type("em3");
            Method withAccount = repo.getClass().getMethod("o1", accountType,
                    kotlin.jvm.functions.Function1.class, baseContinuation);
            Object relationship = type("ny3").getConstructor(type("fy5"), type("w6a"), baseContinuation)
                    .newInstance(senderRepository, moment, null);
            if (!Boolean.TRUE.equals(runStock(deadline, withAccount, repo, account, relationship))) return stock;
            Object audience = type("vh").getConstructor(Object.class, Object.class, baseContinuation, byte.class)
                    .newInstance(moment, senderRepository, null, (byte) 12);
            if (!Boolean.TRUE.equals(runStock(deadline, withAccount, repo, account, audience))) return stock;
            Object sender = runStock(deadline, senderRepository.getClass().getMethod("b", String.class, continuation),
                    senderRepository, senderId);
            if (account != activeAccount(repo) || !LocketSettings.PIN_A_LOCKET.isActive()
                    || !Objects.equals(owner, prefs.getString(OWNER, null)) || !id.equals(prefs.getString(MOMENT, null))) {
                return stock;
            }
            String name = sender == null ? "" : (String) sender.getClass().getMethod("c").invoke(sender);
            String photo = sender == null ? null : (String) sender.getClass().getMethod("b").invoke(sender);
            return stock.getClass().getConstructor(int.class, String.class, boolean.class, moment.getClass(),
                            String.class, int.class, int.class, String.class, String.class, String.class, boolean.class, long.class)
                    .newInstance(field(stock, "a"), field(stock, "b"), field(stock, "c"), moment, null,
                            0, 0, name == null ? "" : name, photo, null,
                            sender == null, field(stock, "l"));
        } catch (ReflectiveOperationException | RuntimeException e) {
            LocketLogger.e("LocketPin", "Could not resolve the pinned History moment", e);
            return stock;
        }
    }

    private static Object runStock(long deadline, Method method, Object receiver, Object... arguments)
            throws ReflectiveOperationException {
        Function2<Object, Object, Object> block = (scope, continuation) -> {
            Object[] call = new Object[arguments.length + 1];
            System.arraycopy(arguments, 0, call, 0, arguments.length);
            call[arguments.length] = continuation;
            try {
                return method.invoke(receiver, call);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
        Class<?> continuationType = type("em3");
        Class<?> contextType = type("kotlin.coroutines.CoroutineContext");
        Class<?> adapterType = type("lf8");
        var adapter = adapterType.getConstructor(continuationType, contextType, Function2.class, continuationType);
        Method start = adapterType.getMethod("invokeSuspend", Object.class);
        Method getContext = continuationType.getMethod("getContext");
        Object unit = type("kotlin.Unit").getField("a").get(null);
        Function2<Object, Object, Object> adapted = (scope, completion) -> {
            try {
                // The stock repository methods require a ContinuationImpl.
                return start.invoke(adapter.newInstance(completion, getContext.invoke(completion), block, null), unit);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
        Method timeout = type("av7").getMethod("z0", long.class, Function2.class, continuationType);
        Object context = type("kotlin.coroutines.g").getField("a").get(null);
        Function2<Object, Object, Object> bounded = (scope, completion) -> {
            try {
                return timeout.invoke(null, deadline - SystemClock.elapsedRealtime(), adapted, completion);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
        return type("sqa").getMethod("R", type("kotlin.coroutines.CoroutineContext"), Function2.class)
                 .invoke(null, context, bounded);
    }

    private static Object activeAccount(Object repo) throws ReflectiveOperationException {
        if (repo == null) return null;
        Object session = field(repo, "X1");
        Object flow = field(field(session, "i"), "a");
        Object state = flow.getClass().getMethod("getValue").invoke(flow);
        if (!type("tae").isInstance(state)) return null;
        Object account = field(field(state, "a"), "a");
        return Boolean.TRUE.equals(session.getClass().getMethod("e", account.getClass()).invoke(session, account))
                ? account : null;
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getField(name).get(object);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }
}
