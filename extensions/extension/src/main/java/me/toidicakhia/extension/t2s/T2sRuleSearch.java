package me.toidicakhia.extension.t2s;

import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Runtime support for the T2S "Search rules" patch.
 *
 * <p>The Speaking text process screen is Jetpack Compose. The patch adds a
 * Compose text field bound to the LiveData created here and filters the
 * pre-made/custom rule lists through {@link #filterPremade} and
 * {@link #filterCustom}. Compose lambdas are exposed as dynamic proxies so
 * this extension can stay free of compile-time references to the obfuscated
 * app classes.</p>
 */
public final class T2sRuleSearch {

    private static final int SEARCH_LABEL_RES = 0x7f110233; // search_menu_title
    private static final int SEARCH_HINT_RES = 0x7f110013; // abc_search_hint

    private static volatile Context appContext;
    private static volatile Object queryLiveData;
    private static volatile Object onValueChange;
    private static volatile Object unit;
    private static volatile Method renderTextMethod;
    private static final HashMap<Integer, Object> textLambdas = new HashMap<>();

    private T2sRuleSearch() {
    }

    public static Object getQueryLiveData() {
        Object state = queryLiveData;
        if (state != null) {
            return state;
        }
        synchronized (T2sRuleSearch.class) {
            if (queryLiveData == null) {
                try {
                    Class<?> stateClass = Class.forName("l.si3");
                    Constructor<?> ctor = stateClass.getConstructor(Object.class);
                    ctor.setAccessible(true);
                    queryLiveData = ctor.newInstance("");
                } catch (Throwable t) {
                    throw new RuntimeException("T2S search: cannot create query state", t);
                }
            }
            return queryLiveData;
        }
    }

    public static void onActivityCreate(Activity activity) {
        if (activity != null) {
            appContext = activity.getApplicationContext();
        }
        setQuery("");
    }

    public static Object newQueryOnValueChange() {
        Object callback = onValueChange;
        if (callback != null) {
            return callback;
        }
        synchronized (T2sRuleSearch.class) {
            if (onValueChange == null) {
                try {
                    Class<?> functionClass = Class.forName("l.q52");
                    onValueChange = Proxy.newProxyInstance(
                            functionClass.getClassLoader(),
                            new Class<?>[]{functionClass},
                            new InvocationHandler() {
                                @Override
                                public Object invoke(Object proxy, Method method, Object[] args) {
                                    if (method.getDeclaringClass() == Object.class) {
                                        return objectMethod(proxy, method, args);
                                    }
                                    if ("M".equals(method.getName()) && args != null && args.length == 1) {
                                        setQuery(args[0] instanceof String ? (String) args[0] : "");
                                        return unit();
                                    }
                                    return null;
                                }
                            });
                } catch (Throwable t) {
                    throw new RuntimeException("T2S search: cannot create text callback", t);
                }
            }
            return onValueChange;
        }
    }

    public static Object newTextLambda(int stringRes) {
        synchronized (textLambdas) {
            Object cached = textLambdas.get(stringRes);
            if (cached != null) {
                return cached;
            }
            try {
                Class<?> composerLambda = Class.forName("l.e62");
                Object lambda = Proxy.newProxyInstance(
                        composerLambda.getClassLoader(),
                        new Class<?>[]{composerLambda},
                        new InvocationHandler() {
                            @Override
                            public Object invoke(Object proxy, Method method, Object[] args) {
                                if (method.getDeclaringClass() == Object.class) {
                                    return objectMethod(proxy, method, args);
                                }
                                if ("i0".equals(method.getName()) && args != null && args.length == 2) {
                                    renderText(stringRes, args[0]);
                                    return unit();
                                }
                                return null;
                            }
                        });
                textLambdas.put(stringRes, lambda);
                return lambda;
            } catch (Throwable t) {
                throw new RuntimeException("T2S search: cannot create text lambda", t);
            }
        }
    }

    public static int getSearchLabelRes() {
        return SEARCH_LABEL_RES;
    }

    public static int getSearchHintRes() {
        return SEARCH_HINT_RES;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> filterPremade(List<?> rules, String query) {
        String needle = normalize(query);
        if (rules == null || needle.isEmpty()) {
            return (List<Object>) rules;
        }
        Resources resources = appContext != null ? appContext.getResources() : null;
        ArrayList<Object> filtered = new ArrayList<>();
        for (Object rule : rules) {
            boolean matches = false;
            if (resources != null) {
                try {
                    int titleRes = number(invokeNoArg(rule, "getTitle"));
                    int summaryRes = number(invokeNoArg(rule, "d"));
                    matches = contains(resources.getString(titleRes), needle)
                            || contains(resources.getString(summaryRes), needle);
                } catch (Throwable ignored) {
                }
            }
            if (matches) {
                filtered.add(rule);
            }
        }
        return filtered;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> filterCustom(List<?> rules, String query) {
        String needle = normalize(query);
        if (rules == null || needle.isEmpty()) {
            return (List<Object>) rules;
        }
        ArrayList<Object> filtered = new ArrayList<>();
        for (Object rule : rules) {
            boolean matches = contains(readFieldString(rule, "a"), needle)
                    || contains(readFieldString(rule, "b"), needle);
            if (!matches) {
                Object entity = readField(rule, "c");
                if (entity != null) {
                    matches = contains(readFieldString(entity, "e"), needle)
                            || contains(readFieldString(entity, "f"), needle);
                }
            }
            if (matches) {
                filtered.add(rule);
            }
        }
        return filtered;
    }

    public static Object newCustomListState(Object originalState) {
        try {
            Class<?> stateInterface = Class.forName("l.h95");
            return Proxy.newProxyInstance(
                    stateInterface.getClassLoader(),
                    new Class<?>[]{stateInterface},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, Method method, Object[] args) {
                            if (method.getDeclaringClass() == Object.class) {
                                return objectMethod(proxy, method, args);
                            }
                            if ("getValue".equals(method.getName())) {
                                try {
                                    Method getter = findMethod(originalState.getClass(), "getValue", new Class<?>[0]);
                                    Object list = getter == null ? null : getter.invoke(originalState);
                                    return filterCustom((List<?>) list, currentQuery());
                                } catch (Throwable ignored) {
                                    return null;
                                }
                            }
                            return null;
                        }
                    });
        } catch (Throwable t) {
            throw new RuntimeException("T2S search: cannot create custom list state", t);
        }
    }

    private static String currentQuery() {
        try {
            Method getter = findMethod(getQueryLiveData().getClass(), "getValue", new Class<?>[0]);
            Object value = getter == null ? null : getter.invoke(getQueryLiveData());
            return value instanceof String ? (String) value : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static boolean hasQuery(String query) {
        return !normalize(query).isEmpty();
    }

    private static void setQuery(String value) {
        try {
            Object state = getQueryLiveData();
            Method setter = findMethod(state.getClass(), "q", new Class<?>[]{Object.class});
            if (setter != null) {
                setter.setAccessible(true);
                setter.invoke(state, value == null ? "" : value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void renderText(int stringRes, Object composer) {
        try {
            Method method = renderTextMethod;
            if (method == null) {
                Class<?> textClass = Class.forName("l.xk0");
                for (Method candidate : textClass.getDeclaredMethods()) {
                    Class<?>[] parameters = candidate.getParameterTypes();
                    if (candidate.getName().equals("c")
                            && parameters.length == 20
                            && parameters[0] == int.class) {
                        method = candidate;
                        break;
                    }
                }
                if (method == null) {
                    return;
                }
                method.setAccessible(true);
                renderTextMethod = method;
            }
            method.invoke(null,
                    stringRes,
                    null,
                    0L,
                    0L,
                    null,
                    null,
                    null,
                    0L,
                    null,
                    null,
                    0L,
                    0,
                    Boolean.FALSE,
                    0,
                    null,
                    null,
                    composer,
                    0,
                    0,
                    0xfffe);
        } catch (Throwable ignored) {
        }
    }

    private static Object unit() {
        Object value = unit;
        if (value != null) {
            return value;
        }
        try {
            Class<?> unitClass = Class.forName("l.he6");
            Field field = unitClass.getField("a");
            unit = field.get(null);
        } catch (Throwable ignored) {
            unit = new Object();
        }
        return unit;
    }

    private static Object objectMethod(Object proxy, Method method, Object[] args) {
        String name = method.getName();
        if ("hashCode".equals(name)) {
            return System.identityHashCode(proxy);
        }
        if ("equals".equals(name)) {
            return args != null && args.length == 1 && proxy == args[0];
        }
        if ("toString".equals(name)) {
            return "T2sRuleSearchProxy";
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String name) throws Exception {
        Method method = findMethod(target.getClass(), name, new Class<?>[0]);
        if (method == null) {
            return null;
        }
        method.setAccessible(true);
        return method.invoke(target);
    }

    private static Method findMethod(Class<?> type, String name, Class<?>[] parameterTypes) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    private static Object readField(Object target, String name) {
        for (Class<?> current = target.getClass(); current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static String readFieldString(Object target, String name) {
        Object value = readField(target, name);
        return value instanceof String ? (String) value : null;
    }

    private static int number(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static String normalize(String query) {
        return query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean contains(String text, String needle) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(needle);
    }
}
