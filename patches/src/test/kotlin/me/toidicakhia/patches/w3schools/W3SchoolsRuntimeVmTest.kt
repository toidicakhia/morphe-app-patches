// patches/src/test/kotlin/me/toidicakhia/patches/w3schools/W3SchoolsRuntimeVmTest.kt
package me.toidicakhia.patches.w3schools

import me.toidicakhia.patches.w3schools.learning.quizStudyHelperBootstrapSnippet
import me.toidicakhia.patches.w3schools.shared.AkiraRuntime
import me.toidicakhia.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class W3SchoolsRuntimeVmTest {
    companion object {
        private val cachedNodeCmd: String? by lazy {
            val cmd = if (System.getProperty("os.name").lowercase().contains("win")) "node.exe" else "node"
            val exit = runCatching { ProcessBuilder(cmd, "--version").start().waitFor() }.getOrDefault(-1)
            if (exit == 0) cmd else null
        }

        internal fun resolveNodeCommand(): String? = cachedNodeCmd

        internal fun quoteJs(value: String): String =
            "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""

        private val SANDBOX_PRELUDE = """
            const assert = require('node:assert');
            const vm = require('node:vm');

            const findNodes = (node, pred, out = []) => {
              if (!node || typeof node !== 'object') return out;
              if (Array.isArray(node)) { for (const c of node) findNodes(c, pred, out); return out; }
              if (pred(node)) out.push(node);
              if (node.p && node.p.children !== undefined) findNodes(node.p.children, pred, out);
              return out;
            };

            let reads = 0, store = {};
            const mkBox = () => {
              const listenerLists = {};
              const listeners = {};
              const classes = new Set(['dark']);
              const meta = { nodeName: 'META', name: 'viewport', content: 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no, viewport-fit=cover' };
              const themeColorMeta = { content: '#2c2c2c', dataset: {} };
              let qsaCalls = 0, moCallback = null, elMoCallback = null, headTakeRecords = 0;
              const box = {
                __nativeMqls: [],
                localStorage: {
                  getItem: k => { reads++; return k in store ? store[k] : null; },
                  setItem: (k, v) => { store[k] = String(v); },
                },
                addEventListener: (ev, fn) => {
                  if (!listenerLists[ev]) {
                    listenerLists[ev] = [];
                    listeners[ev] = e => { for (const f of [...listenerLists[ev]]) f(e); };
                  }
                  listenerLists[ev].push(fn);
                },
                matchMedia: q => {
                  const addEvListeners = [];
                  const legacyListeners = [];
                  const entry = {
                    media: q,
                    matches: false,
                    onchange: null,
                    addEventListener: (ty, fn, opt) => {
                      if (ty !== 'change' || !fn) return;
                      const cp = typeof opt === 'boolean' ? opt : !!(opt && typeof opt === 'object' && opt.capture);
                      const once = !!(opt && typeof opt === 'object' && opt.once);
                      const passive = !!(opt && typeof opt === 'object' && opt.passive);
                      const signal = opt && typeof opt === 'object' ? opt.signal : undefined;
                      if (!addEvListeners.some(x => x.fn === fn && x.cp === cp)) addEvListeners.push({ fn, cp, once, passive, signal });
                    },
                    __nativeAddEvListeners: addEvListeners,
                    removeEventListener: (ty, fn, opt) => {
                      if (ty !== 'change' || !fn) return;
                      const cp = typeof opt === 'boolean' ? opt : !!(opt && typeof opt === 'object' && opt.capture);
                      for (let i = addEvListeners.length - 1; i >= 0; i--) {
                        if (addEvListeners[i].fn === fn && addEvListeners[i].cp === cp) addEvListeners.splice(i, 1);
                      }
                    },
                    addListener: fn => {
                      if (fn && !legacyListeners.includes(fn)) legacyListeners.push(fn);
                    },
                    removeListener: fn => {
                      const idx = legacyListeners.indexOf(fn);
                      if (idx >= 0) legacyListeners.splice(idx, 1);
                    },
                    __fireNativeChange: newMatches => {
                      entry.matches = newMatches;
                      const e = { type: 'change', media: q, matches: newMatches, target: entry, currentTarget: entry };
                      for (const rec of [...addEvListeners]) {
                        if (rec.once) {
                          const idx = addEvListeners.indexOf(rec);
                          if (idx >= 0) addEvListeners.splice(idx, 1);
                        }
                        if (typeof rec.fn === 'function') rec.fn.call(entry, e);
                        else if (rec.fn && typeof rec.fn.handleEvent === 'function') rec.fn.handleEvent(e);
                      }
                      for (const fn of [...legacyListeners]) {
                        if (typeof fn === 'function') fn.call(entry, e);
                        else if (fn && typeof fn.handleEvent === 'function') fn.handleEvent(e);
                      }
                      if (typeof entry.onchange === 'function') entry.onchange.call(entry, e);
                    },
                  };
                  box.__nativeMqls.push(entry);
                  return entry;
                },
                MutationObserver: class {
                  constructor(cb) { this.cb = cb; this.target = null; }
                  observe(target) {
                    this.target = target;
                    if (target === box.document.documentElement) elMoCallback = this.cb;
                    else moCallback = this.cb;
                  }
                  takeRecords() { if (this.target === box.document.head) headTakeRecords++; return []; }
                },
                document: {
                  readyState: 'complete',
                  head: {
                    querySelector: sel => sel === 'meta[name="theme-color"]' ? themeColorMeta : null,
                  },
                  documentElement: {
                    classList: {
                      add: (...cls) => { for (const c of cls) classes.add(c); },
                      remove: (...cls) => { for (const c of cls) classes.delete(c); },
                      toggle: (cls, force) => { force ? classes.add(cls) : classes.delete(cls); },
                      contains: cls => classes.has(cls),
                    },
                  },
                  addEventListener: () => {},
                  querySelectorAll: () => { qsaCalls++; return [meta]; },
                },
              };
              box.globalThis = box;
              return { box, classes, meta, themeColorMeta, listeners, getQsaCalls: () => qsaCalls, getMoCallback: () => moCallback, getElMoCallback: () => elMoCallback, getHeadTakeRecords: () => headTakeRecords };
            };
        """.trimIndent()
    }

    private fun runNodeVmTest(testBodyJs: String) {
        val nodeCmd = resolveNodeCommand() ?: return
        val scriptFile = Files.createTempFile("w3s_vm_test_", ".cjs").toFile()
        try {
            scriptFile.writeText(
                """
                $SANDBOX_PRELUDE
                (async () => {
                $testBodyJs
                })().catch(err => { console.error(err); process.exit(1); });
                """.trimIndent(),
            )
            val proc = ProcessBuilder(nodeCmd, scriptFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            assertEquals(0, proc.waitFor(), "Node VM runtime test failed:\n$out")
        } finally {
            scriptFile.delete()
        }
    }

    @Test
    fun `AkiraRuntime caches localStorage, supports master switch, storage events, and blocks prototype pollution`() {
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val bootOff = AkiraRuntime.bootstrapScript(startEnabled = false)

        runNodeVmTest(
            """
            const { box: b1, classes, meta, listeners } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, b1);
            // Re-running bootstrap (e.g. second turbopack chunk) must not re-run snippets or double-wrap matchMedia
            const wrappedMatchMedia = b1.matchMedia;
            vm.runInNewContext(${quoteJs(bootOn)}, b1);
            assert.strictEqual(b1.matchMedia, wrappedMatchMedia, 'matchMedia must not be double-wrapped');

            const rt = b1.__w3sAkira;
            assert.strictEqual(rt.g('unlimitedEnergy', true), true);
            assert.strictEqual(rt.g('fastStartup', false), false);
            assert.strictEqual(rt.v('enablePinchZoom.maxScale', '5'), '5');
            assert.strictEqual(reads, 1, 'Expected O(1) cached localStorage read across bootstrap + snippets');

            const snap1 = rt.snap();
            assert.strictEqual(rt.snap(), snap1, 'useSyncExternalStore requires referential stability');

            let notified = 0;
            const unsub = rt.sub(() => { notified++; });
            rt.s({ unlimitedEnergy: false, amoledDarkTheme: false, 'enablePinchZoom.maxScale': '10' });
            assert.strictEqual(notified, 1);
            assert.notStrictEqual(rt.snap(), snap1);
            assert.strictEqual(rt.v('enablePinchZoom.maxScale', '5'), '10');
            assert.strictEqual(meta.content.includes('maximum-scale=10'), true);

            rt.s({ __enabled: false, unlimitedEnergy: true, amoledDarkTheme: true });
            assert.strictEqual(rt.g('unlimitedEnergy', true), false);
            assert.strictEqual(classes.has('akira-amoled'), false);

            rt.r();
            assert.strictEqual(rt.g('unlimitedEnergy', true), true);
            assert.strictEqual(classes.has('akira-amoled'), true);
            assert.strictEqual(classes.has('akira-ui-sans'), true);
            assert.strictEqual(classes.has('akira-reduce-motion'), false);
            assert.strictEqual(meta.content.includes('maximum-scale=5'), true);
            unsub();

            // Corrupt localStorage recovery via storage event
            store['w3s-akira-patches'] = '{corrupt';
            listeners.storage({ key: 'w3s-akira-patches' });
            assert.strictEqual(rt.g('unlimitedEnergy', true), true);

            // startEnabled = false boot
            store = {};
            const { box: b2 } = mkBox();
            vm.runInNewContext(${quoteJs(bootOff)}, b2);
            assert.strictEqual(b2.__w3sAkira.def(), false);
            assert.strictEqual(b2.__w3sAkira.g('unlimitedEnergy', true), false);
            b2.__w3sAkira.s({ __enabled: true });
            assert.strictEqual(b2.__w3sAkira.g('unlimitedEnergy', true), true);

            // Prototype pollution hardening on AkiraRuntime R(), S(), g(), v()
            store['w3s-akira-patches'] = '{"__proto__":{"polluted":true},"constructor":{"bad":1},"prototype":{"bad":2},"unlimitedEnergy":false}';
            listeners.storage({ key: 'w3s-akira-patches' });
            assert.strictEqual(({}).polluted, undefined);
            assert.strictEqual(rt.g('unlimitedEnergy', true), false);
            assert.strictEqual(rt.g('toString', true), true);
            assert.strictEqual(rt.v('toString', 'def'), 'def');

            const poisoned = JSON.parse('{"__proto__":{"evil":1},"constructor":"x","prototype":"y","fastStartup":true}');
            rt.s(poisoned);
            assert.strictEqual(({}).evil, undefined);
            assert.strictEqual(Object.prototype.hasOwnProperty.call(JSON.parse(store['w3s-akira-patches']), 'constructor'), false);
            assert.strictEqual(Object.prototype.hasOwnProperty.call(JSON.parse(store['w3s-akira-patches']), 'prototype'), false);
            assert.strictEqual(rt.g('fastStartup', false), true);
            """.trimIndent(),
        )
    }

    @Test
    fun `AmoledDarkTheme, PinchToZoom, CustomFont, CodeTheme, CleanTopBar, and DefaultStartTab sync live in VM`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val navChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}nav.js")
        val statusBarFn = Regex("""function u\(e\)\{.*?u\(a\.dark\)\)\)\}""").find(navChunk)?.value
            ?: error("Missing patched StatusBar function in nav.js")
        val startTabChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}starttab.js")
        val energyChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}energy.js")
        val topBarFn =
            Regex("""function TopBar\(\{orientation:m="row"\}\)\{.*?return"column"===m\?.*?:T\}""").find(energyChunk)?.value
                ?: error("Missing patched TopBar function in energy.js")

        runNodeVmTest(
            """
            const { box: b1, classes, meta, themeColorMeta, getQsaCalls, getMoCallback, getElMoCallback, getHeadTakeRecords } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, b1);
            const rt = b1.__w3sAkira;

            assert.strictEqual(classes.has('akira-amoled'), true);
            assert.strictEqual(themeColorMeta.content, '#000000');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, '#2c2c2c');
            assert.strictEqual(classes.has('akira-ui-sans'), true);
            assert.strictEqual(classes.has('akira-code-dracula'), true);
            assert.strictEqual(classes.has('akira-codesz-13'), true);
            assert.strictEqual(meta.content.includes('maximum-scale=5'), true);

            // AmoledDarkTheme documentElement .dark MutationObserver live-syncs theme-color without overwriting app light-mode color
            classes.delete('dark');
            getElMoCallback()();
            assert.strictEqual(themeColorMeta.content, '#2c2c2c');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, undefined);
            classes.add('dark');
            getElMoCallback()();
            assert.strictEqual(themeColorMeta.content, '#000000');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, '#2c2c2c');
            classes.delete('dark');
            themeColorMeta.content = '#ffffff';
            getElMoCallback()();
            assert.strictEqual(themeColorMeta.content, '#ffffff', 'Must preserve app light-mode theme-color');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, undefined);
            themeColorMeta.content = '#2c2c2c';
            classes.add('dark');
            getElMoCallback()();
            assert.strictEqual(themeColorMeta.content, '#000000');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, '#2c2c2c');

            // Pinch-to-zoom MutationObserver filtering + takeRecords drain
            const qsaBefore = getQsaCalls();
            const trBefore = getHeadTakeRecords();
            getMoCallback()([{ type: 'childList', addedNodes: [{ nodeName: 'SCRIPT', childElementCount: 0 }], removedNodes: [] }]);
            assert.strictEqual(getQsaCalls(), qsaBefore, 'Unrelated head mutation must not trigger querySelectorAll');
            getMoCallback()([{ type: 'attributes', target: { nodeName: 'META', name: 'viewport' } }]);
            assert.strictEqual(getQsaCalls(), qsaBefore + 1, 'Viewport meta attribute change must trigger update');
            assert.strictEqual(getHeadTakeRecords(), trBefore + 1, 'Pinch-to-zoom update must drain self-triggered MutationObserver records');
            getMoCallback()([{ type: 'childList', addedNodes: [{ nodeName: 'META', name: 'viewport' }], removedNodes: [] }]);
            assert.strictEqual(getQsaCalls(), qsaBefore + 2, 'Viewport meta insertion must trigger update');
            rt.s({ enablePinchZoom: false });
            assert.strictEqual(meta.content.includes('user-scalable=no'), true);
            rt.r();

            // Live multi-palette StatusBar & theme-color meta sync check
            let sbCalls = 0;
            b1.d = () => { sbCalls++; };
            vm.runInNewContext('var a;' + ${quoteJs(statusBarFn)} + '; globalThis.__callU = u; globalThis.__getA = () => a;', b1);
            b1.__callU(true);
            assert.strictEqual(b1.__getA().color, '#000000');
            assert.strictEqual(themeColorMeta.content, '#000000');
            rt.s({ 'amoledDarkTheme.palette': 'midnight' });
            assert.strictEqual(classes.has('akira-theme-midnight'), true);
            assert.strictEqual(classes.has('akira-amoled'), false);
            assert.strictEqual(b1.__getA().color, '#0b1120');
            assert.strictEqual(themeColorMeta.content, '#0b1120');
            rt.s({ 'amoledDarkTheme.palette': 'nord' });
            assert.strictEqual(classes.has('akira-theme-nord'), true);
            assert.strictEqual(b1.__getA().color, '#2e3440');
            rt.s({ 'amoledDarkTheme.palette': 'catppuccin' });
            assert.strictEqual(classes.has('akira-theme-catppuccin'), true);
            assert.strictEqual(b1.__getA().color, '#1e1e2e');
            rt.s({ 'amoledDarkTheme.palette': 'gruvbox' });
            assert.strictEqual(classes.has('akira-theme-gruvbox'), true);
            assert.strictEqual(b1.__getA().color, '#1d2021');
            rt.s({ 'amoledDarkTheme.palette': 'toString' });
            assert.strictEqual(classes.has('akira-amoled'), true);
            assert.strictEqual(b1.__getA().color, '#000000');
            rt.s({ amoledDarkTheme: false });
            assert.strictEqual(classes.has('akira-theme-gruvbox'), false);
            assert.strictEqual(b1.__getA().color, '#2c2c2c');
            assert.strictEqual(themeColorMeta.content, '#2c2c2c');
            assert.strictEqual(themeColorMeta.dataset.akiraOrig, undefined);
            b1.__callU(false);
            assert.strictEqual(b1.__getA().color, '#ffffff');
            rt.r();

            // Live CustomFont class switching
            rt.s({ 'customFont.ui': 'mono', 'customFont.code': 'sysmono' });
            assert.strictEqual(classes.has('akira-ui-mono'), true);
            assert.strictEqual(classes.has('akira-ui-sans'), false);
            assert.strictEqual(classes.has('akira-code-sysmono'), true);
            rt.s({ 'customFont.ui': 'pixel', 'customFont.code': 'sans' });
            assert.strictEqual(classes.has('akira-ui-mono'), false);
            assert.strictEqual(classes.has('akira-code-sans'), true);
            rt.s({ customFont: false });
            assert.strictEqual(classes.has('akira-code-sans'), false);
            rt.r();

            // Live CodeTheme class switching + corrupt fallback + disable cleanup
            rt.s({ 'codeTheme.palette': 'tokyo-night', 'codeTheme.fontSize': '15' });
            assert.strictEqual(classes.has('akira-code-tokyo-night'), true);
            assert.strictEqual(classes.has('akira-code-dracula'), false);
            assert.strictEqual(classes.has('akira-codesz-15'), true);
            rt.s({ 'codeTheme.palette': 'bogus', 'codeTheme.fontSize': '99' });
            assert.strictEqual(classes.has('akira-code-dracula'), true);
            assert.strictEqual(classes.has('akira-codesz-13'), true);
            rt.s({ codeTheme: false });
            assert.strictEqual(classes.has('akira-code-dracula'), false);
            assert.strictEqual(classes.has('akira-codesz-13'), false);
            rt.r();

            // CleanTopBar live useSyncExternalStore + useRef fallback identity + UnlimitedEnergy filter behavior
            let topSubCalls = 0;
            const seenTopSubs = [], seenTopSnaps = [];
            b1.rt = { useRouter: () => ({}) };
            b1.au = { useAuthenticator: () => ({ authStatus: 'authenticated' }) };
            b1.us = { useUser: () => ({ isFreeUser: true, isLoading: false }) };
            b1.en = { useEnergy: () => ({ energy: { chargeCount: 2, currentEnergy: 2 }, hasLoaded: false }) };
            b1.Rc = {
              useState: x => [x, () => {}],
              useRef: v => ({ current: v }),
              useSyncExternalStore: (sub, snap) => { topSubCalls++; seenTopSubs.push(sub); seenTopSnaps.push(snap); return snap(); },
            };
            b1.X = () => 'X'; b1.I = { EnergyTopBarBatteryIcon: 'EB', BatteryIcon: 'B', InfinityIcon: 'INF' };
            b1.j = { jsx: (t, p) => ({ t, p }) };
            vm.runInNewContext(${quoteJs(topBarFn)} + '; globalThis.__topBar = TopBar;', b1);
            assert.deepStrictEqual(Array.from(b1.__topBar({ orientation: 'row' }).map(x => x.key)), ['xp', 'energy']);
            assert.strictEqual(topSubCalls, 1);
            rt.s({ 'cleanTopBar.hideXp': true, 'cleanTopBar.hideStreak': false, 'cleanTopBar.hideEnergy': true });
            assert.deepStrictEqual(Array.from(b1.__topBar({ orientation: 'row' }).map(x => x.key)), ['streak']);
            rt.s({ cleanTopBar: false });
            assert.deepStrictEqual(Array.from(b1.__topBar({ orientation: 'row' }).map(x => x.key)), ['xp', 'streak', 'energy']);
            rt.r();

            const topHooks = [];
            let topHookIdx = 0;
            b1.Rc.useRef = v => { if (!(topHookIdx in topHooks)) topHooks[topHookIdx] = { current: v }; return topHooks[topHookIdx++]; };
            b1.Rc.useState = x => { if (!(topHookIdx in topHooks)) topHooks[topHookIdx] = [x, () => {}]; return topHooks[topHookIdx++]; };
            b1.__w3sAkira = null;
            topHookIdx = 0; b1.__topBar({ orientation: 'row' });
            topHookIdx = 0; b1.__topBar({ orientation: 'row' });
            assert.strictEqual(seenTopSubs[1], seenTopSubs[2], 'CleanTopBar fallback sub must keep referential identity');
            assert.strictEqual(seenTopSnaps[1], seenTopSnaps[2], 'CleanTopBar fallback snap must keep referential identity');
            b1.__w3sAkira = rt;

            // DefaultStartTab allowlist + redirect behavior
            vm.runInNewContext(${quoteJs(startTabChunk)} + '; globalThis.__bootRoute = bootRoute;', b1);
            const runStartTab = async () => {
              let dest = null;
              await b1.__bootRoute({ fetchAuthSession: () => Promise.resolve({ tokens: { accessToken: 'tok' } }) }, { replace: r => { dest = r; } }, () => {}, false);
              return dest;
            };
            rt.s({ 'defaultStartTab.route': '/duel' });
            assert.strictEqual(await runStartTab(), '/duel');
            rt.s({ 'defaultStartTab.route': '/evil' });
            assert.strictEqual(await runStartTab(), '/home');
            rt.s({ defaultStartTab: false, 'defaultStartTab.route': '/duel' });
            assert.strictEqual(await runStartTab(), '/home');
            """.trimIndent(),
        )
    }

    @Test
    fun `ReduceMotion matchMedia proxy handles listeners, native gating, AbortSignal, and ignores negated or compound queries`() {
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)

        runNodeVmTest(
            """
            const { box: b1, classes } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, b1);
            const rt = b1.__w3sAkira;

            assert.strictEqual(classes.has('akira-reduce-motion'), false);
            const cachedReduceMql = b1.matchMedia('(prefers-reduced-motion: reduce)');
            const cachedNoPrefMql = b1.matchMedia('(prefers-reduced-motion: no-preference)');
            const allAndReduceMql = b1.matchMedia('all and (prefers-reduced-motion: reduce)');
            const onlyAllNoPrefMql = b1.matchMedia('only all and (prefers-reduced-motion: no-preference)');
            assert.strictEqual(cachedReduceMql.matches, false);
            assert.strictEqual(cachedNoPrefMql.matches, false);
            assert.strictEqual(b1.matchMedia('(prefers-color-scheme: dark)').matches, false);

            // Negated, compound, comma-separated, and invalid queries must NOT be hijacked (return native MQL untouched)
            const nonHijackedQueries = [
              'not (prefers-reduced-motion: reduce)',
              'not all and (prefers-reduced-motion: reduce)',
              '(prefers-reduced-motion: reduce) and (min-width: 768px)',
              '(min-width: 768px) and (prefers-reduced-motion: reduce)',
              '(prefers-reduced-motion: reduce), (prefers-color-scheme: dark)',
              '(prefers-reduced-motion: bogus)',
            ];
            const nonHijackedPairs = nonHijackedQueries.map(q => {
              const beforeLen = b1.__nativeMqls.length;
              const mql = b1.matchMedia(q);
              const nativeEntry = b1.__nativeMqls[beforeLen];
              assert.strictEqual(mql, nativeEntry, 'Must return native MQL directly without proxy for: ' + q);
              const events = [];
              mql.addEventListener('change', e => events.push(e.matches));
              return { q, mql, events };
            });

            // Live matchMedia change notifications (addEventListener, once, dedup, AbortSignal, onchange, OS-state sync, case-insensitivity)
            const mqlEvents = [], onceEvents = [], legacyEvents = [], onchangeEvents = [], abortedEvents = [];
            const onMqlChange = function(e) { mqlEvents.push({ matches: e.matches, media: e.media, targetOk: e.target === cachedReduceMql && this === cachedReduceMql }); };
            const onMqlOnce = e => onceEvents.push(e.matches);
            const onMqlLegacy = e => legacyEvents.push(e.matches);
            const onMqlProp = function(e) { onchangeEvents.push({ matches: e.matches, thisOk: this === cachedReduceMql }); };
            const abortListeners = [];
            const liveSignal = { aborted: false, addEventListener: (ev, fn) => { if (ev === 'abort') abortListeners.push(fn); } };
            const preAbortedSignal = { aborted: true, addEventListener: () => { throw new Error('must not subscribe to already-aborted signal'); } };
            cachedReduceMql.addEventListener('change', onMqlChange);
            cachedReduceMql.addEventListener('change', onMqlChange); // duplicate ignored
            cachedReduceMql.addEventListener('change', onMqlOnce, { once: true });
            cachedReduceMql.addEventListener('change', e => abortedEvents.push(e.matches), { signal: preAbortedSignal });
            cachedReduceMql.addEventListener('change', e => abortedEvents.push(e.matches), { signal: liveSignal });
            cachedReduceMql.addListener(onMqlLegacy);
            cachedReduceMql.addListener(onMqlLegacy); // duplicate ignored
            cachedReduceMql.onchange = onMqlProp;
            assert.strictEqual(cachedReduceMql.onchange, onMqlProp);

            liveSignal.aborted = true;
            for (const fn of abortListeners) fn();

            const mixedCaseNoPref = b1.matchMedia('(Prefers-Reduced-Motion: No-Preference)');
            const osMatchedMql = b1.matchMedia('(prefers-reduced-motion: reduce)');
            b1.__nativeMqls[b1.__nativeMqls.length - 1].matches = true;
            const osMatchedEvents = [];
            osMatchedMql.addEventListener('change', e => osMatchedEvents.push(e.matches));

            rt.s({ reduceMotion: true });
            assert.deepStrictEqual(mqlEvents, [{ matches: true, media: '(prefers-reduced-motion: reduce)', targetOk: true }]);
            assert.deepStrictEqual(onceEvents, [true]);
            assert.deepStrictEqual(legacyEvents, [true]);
            assert.deepStrictEqual(onchangeEvents, [{ matches: true, thisOk: true }]);
            assert.deepStrictEqual(abortedEvents, [], 'Aborted AbortSignal listeners must not fire');
            assert.deepStrictEqual(osMatchedEvents, [], 'MQL already matching true via OS must not emit spurious change');
            assert.strictEqual(mixedCaseNoPref.matches, false);
            assert.strictEqual(allAndReduceMql.matches, true);
            assert.strictEqual(onlyAllNoPrefMql.matches, false);
            assert.strictEqual(classes.has('akira-reduce-motion'), true);
            assert.strictEqual(cachedReduceMql.matches, true);
            assert.strictEqual(b1.matchMedia('(prefers-reduced-motion)').matches, true);
            assert.strictEqual(cachedNoPrefMql.matches, false);

            // Negated & compound queries stay untouched when reduceMotion is ON
            for (const { q, mql, events } of nonHijackedPairs) {
              assert.strictEqual(mql.matches, false, 'Non-hijacked query must keep native matches=false: ' + q);
              assert.deepStrictEqual(events, [], 'Non-hijacked query must not receive synthetic toggle events: ' + q);
            }

            rt.s({ reduceMotion: false });
            assert.strictEqual(cachedReduceMql.matches, false);
            assert.strictEqual(cachedNoPrefMql.matches, false);
            assert.deepStrictEqual(mqlEvents.map(x => x.matches), [true, false]);
            assert.deepStrictEqual(onceEvents, [true], 'once listener must fire only once');
            assert.deepStrictEqual(legacyEvents, [true, false]);
            assert.deepStrictEqual(onchangeEvents.map(x => x.matches), [true, false]);

            cachedReduceMql.removeEventListener('change', onMqlChange);
            cachedReduceMql.removeListener(onMqlLegacy);
            cachedReduceMql.onchange = null;
            assert.strictEqual(cachedReduceMql.onchange, null);

            rt.s({ reduceMotion: true });
            assert.strictEqual(cachedReduceMql.matches, true);
            assert.deepStrictEqual(mqlEvents.map(x => x.matches), [true, false], 'removed addEventListener must not fire');
            assert.deepStrictEqual(legacyEvents, [true, false], 'removed addListener must not fire');
            assert.deepStrictEqual(onchangeEvents.map(x => x.matches), [true, false], 'cleared onchange must not fire');

            // Native OS MediaQueryList change events suppressed while reduceMotion is ON and delivered when OFF
            const gatedMql = b1.matchMedia('(prefers-reduced-motion: reduce)');
            const nativeGated = b1.__nativeMqls[b1.__nativeMqls.length - 1];
            const natEv = [], natOnceEv = [], natLegEv = [], natOcEv = [], natObjEv = [], natAbortEv = [];
            const natCb = function(e) { natEv.push({ matches: e.matches, thisOk: this === gatedMql }); };
            const natOnceCb = e => natOnceEv.push(e.matches);
            const natLegCb = function(e) { natLegEv.push({ matches: e.matches, thisOk: this === gatedMql }); };
            const natOcCb = function(e) { natOcEv.push({ matches: e.matches, thisOk: this === gatedMql }); };
            const natObj = { handleEvent(e) { natObjEv.push(e.matches); } };
            const natAbortCbs = [];
            const natSig = { aborted: false, addEventListener: (ev, fn) => { if (ev === 'abort') natAbortCbs.push(fn); } };
            gatedMql.addEventListener('change', natCb);
            gatedMql.addEventListener('change', natOnceCb, { once: true });
            gatedMql.addEventListener('change', natObj);
            gatedMql.addEventListener('change', e => natAbortEv.push(e.matches), { signal: natSig });
            gatedMql.addListener(natLegCb);
            gatedMql.onchange = natOcCb;

            nativeGated.__fireNativeChange(true);
            nativeGated.__fireNativeChange(false);
            assert.deepStrictEqual(natEv, [], 'Native change must be suppressed while reduceMotion is ON');
            assert.deepStrictEqual(natOnceEv, [], 'Native once change must be suppressed while reduceMotion is ON');
            assert.deepStrictEqual(natLegEv, [], 'Native addListener change must be suppressed while reduceMotion is ON');
            assert.deepStrictEqual(natOcEv, [], 'Native onchange must be suppressed while reduceMotion is ON');
            assert.deepStrictEqual(natObjEv, [], 'Native handleEvent must be suppressed while reduceMotion is ON');
            assert.deepStrictEqual(natAbortEv, [], 'Native signal listener must be suppressed while reduceMotion is ON');

            natSig.aborted = true;
            for (const fn of natAbortCbs) fn();

            rt.s({ reduceMotion: false });
            assert.strictEqual(natEv.length, 1);
            assert.strictEqual(natEv[0].matches, false);
            assert.deepStrictEqual(natOnceEv, [false]);
            assert.strictEqual(natLegEv.length, 1);
            assert.strictEqual(natOcEv.length, 1);
            assert.deepStrictEqual(natObjEv, [false]);
            assert.deepStrictEqual(natAbortEv, []);

            const natOffOnceEv = [];
            gatedMql.addEventListener('change', e => natOffOnceEv.push(e.matches), { once: true });
            nativeGated.__fireNativeChange(true);
            assert.deepStrictEqual(natEv.map(x => x.matches), [false, true], 'Native change must deliver when reduceMotion is OFF');
            assert.strictEqual(natEv[1].thisOk, true);
            assert.deepStrictEqual(natOnceEv, [false], 'Synthetically consumed once listener must not fire again natively');
            assert.deepStrictEqual(natOffOnceEv, [true]);
            assert.deepStrictEqual(natLegEv.map(x => x.matches), [false, true]);
            assert.strictEqual(natLegEv[1].thisOk, true);
            assert.deepStrictEqual(natOcEv.map(x => x.matches), [false, true]);
            assert.strictEqual(natOcEv[1].thisOk, true);
            assert.deepStrictEqual(natObjEv, [false, true]);
            assert.deepStrictEqual(natAbortEv, [], 'Aborted listener must also be removed from native MQL');

            nativeGated.__fireNativeChange(false);
            assert.deepStrictEqual(natOffOnceEv, [true], 'Native once listener must fire only once');

            gatedMql.removeEventListener('change', natCb);
            gatedMql.removeEventListener('change', natObj);
            gatedMql.removeListener(natLegCb);
            gatedMql.onchange = null;
            assert.strictEqual(nativeGated.onchange, null, 'Clearing proxy.onchange must clear native onchange');
            const evCountAfterRm = natEv.length;
            const legCountAfterRm = natLegEv.length;
            const ocCountAfterRm = natOcEv.length;
            const objCountAfterRm = natObjEv.length;
            nativeGated.__fireNativeChange(true);
            nativeGated.__fireNativeChange(false);
            assert.strictEqual(natEv.length, evCountAfterRm, 'removeEventListener must detach wrapper from native MQL');
            assert.strictEqual(natLegEv.length, legCountAfterRm, 'removeListener must detach wrapper from native MQL');
            assert.strictEqual(natOcEv.length, ocCountAfterRm, 'onchange=null must detach wrapper from native MQL');
            assert.strictEqual(natObjEv.length, objCountAfterRm, 'removeEventListener(obj) must detach wrapper from native MQL');

            // Suppressed native event while ON must not consume once listener
            rt.s({ reduceMotion: true });
            const natSuppressedOnce = [];
            gatedMql.addEventListener('change', e => natSuppressedOnce.push(e.matches), { once: true });
            nativeGated.__fireNativeChange(true);
            assert.deepStrictEqual(natSuppressedOnce, []);
            rt.s({ reduceMotion: false });
            assert.deepStrictEqual(natSuppressedOnce, []);
            nativeGated.__fireNativeChange(false);
            assert.deepStrictEqual(natSuppressedOnce, [false], 'Suppressed native event while ON must not consume once listener');
            nativeGated.__fireNativeChange(true);
            assert.deepStrictEqual(natSuppressedOnce, [false]);
            nativeGated.__fireNativeChange(false);

            // (prefers-reduced-motion: no-preference) native OS event suppression while ON & delivery when OFF
            const noPrefGated = b1.matchMedia('(prefers-reduced-motion: no-preference)');
            const nativeNoPref = b1.__nativeMqls[b1.__nativeMqls.length - 1];
            nativeNoPref.matches = true;
            const noPrefEv = [];
            const noPrefCb = e => noPrefEv.push(e.matches);
            noPrefGated.addEventListener('change', noPrefCb);
            rt.s({ reduceMotion: true });
            assert.strictEqual(noPrefGated.matches, false);
            assert.deepStrictEqual(noPrefEv, [false]);
            nativeNoPref.__fireNativeChange(false);
            nativeNoPref.__fireNativeChange(true);
            assert.deepStrictEqual(noPrefEv, [false], 'no-preference native events must be suppressed while reduceMotion is ON');
            rt.s({ reduceMotion: false });
            assert.strictEqual(noPrefGated.matches, true);
            assert.deepStrictEqual(noPrefEv, [false, true]);
            nativeNoPref.__fireNativeChange(false);
            assert.deepStrictEqual(noPrefEv, [false, true, false]);
            noPrefGated.removeEventListener('change', noPrefCb);

            // AbortSignal listener cleanup, prototype-getter options, rapid toggles, and mid-dispatch removal
            const mkTrackSignal = () => {
              const set = new Set();
              return {
                aborted: false,
                addEventListener: (ev, fn) => { if (ev === 'abort') set.add(fn); },
                removeEventListener: (ev, fn) => { if (ev === 'abort') set.delete(fn); },
                abort() { this.aborted = true; for (const fn of [...set]) { set.delete(fn); fn(); } },
                size: () => set.size,
              };
            };
            const manualSig = mkTrackSignal();
            const manualCb = () => {};
            gatedMql.addEventListener('change', manualCb, { signal: manualSig });
            assert.strictEqual(manualSig.size(), 1);
            gatedMql.removeEventListener('change', manualCb);
            assert.strictEqual(manualSig.size(), 0, 'Manual removeEventListener must detach abort listener from AbortSignal');

            const protoSig = mkTrackSignal();
            const protoOpt = Object.create({
              get capture() { return true; },
              get once() { return true; },
              get passive() { return true; },
              get signal() { return protoSig; },
            });
            const protoEv = [];
            gatedMql.addEventListener('change', e => protoEv.push(e.matches), protoOpt);
            const lastNativeRec = nativeGated.__nativeAddEvListeners[nativeGated.__nativeAddEvListeners.length - 1];
            assert.strictEqual(lastNativeRec.cp, true, 'Prototype getter capture must be preserved');
            assert.strictEqual(lastNativeRec.passive, true, 'Prototype getter passive must be preserved');
            assert.strictEqual(lastNativeRec.signal, protoSig, 'Prototype getter signal must be preserved');
            assert.strictEqual(lastNativeRec.once, false, 'Native once must be disabled when handled by wrapper');
            assert.strictEqual(protoSig.size(), 1);
            rt.s({ reduceMotion: true });
            assert.deepStrictEqual(protoEv, [true]);
            assert.strictEqual(protoSig.size(), 0, 'Synthetic once fire must detach abort listener from AbortSignal');
            rt.s({ reduceMotion: false });

            const rapidSig = mkTrackSignal();
            const rapidEv = [];
            gatedMql.addEventListener('change', e => rapidEv.push(e.matches), { signal: rapidSig });
            rt.s({ reduceMotion: true });
            rt.s({ reduceMotion: false });
            rt.s({ reduceMotion: true });
            rapidSig.abort();
            rt.s({ reduceMotion: false });
            nativeGated.__fireNativeChange(true);
            nativeGated.__fireNativeChange(false);
            assert.deepStrictEqual(rapidEv, [true, false, true], 'Aborted signal after rapid toggles must stop both synthetic and native events');

            const removedMidEv = [];
            const midTarget = e => removedMidEv.push(e.matches);
            const midRemover = () => { gatedMql.removeEventListener('change', midTarget); };
            gatedMql.addEventListener('change', midRemover);
            gatedMql.addEventListener('change', midTarget);
            rt.s({ reduceMotion: true });
            assert.deepStrictEqual(removedMidEv, [], 'Listener removed mid-dispatch during synthetic toggle must not fire');
            gatedMql.removeEventListener('change', midRemover);
            """.trimIndent(),
        )
    }

    @Test
    fun `AkiraRuntime cp and CopyCodeButton handle Clipboard API, textarea fallback, state transitions, and unmount cleanup`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val codeblockChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}codeblock.js")
        val codePanelFn = codeblockChunk.substring(
            codeblockChunk.indexOf("function d("),
            codeblockChunk.indexOf("function g("),
        )

        runNodeVmTest(
            """
            const { box: b1 } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, b1);
            const rt = b1.__w3sAkira;

            assert.strictEqual(await rt.cp(''), false);
            assert.strictEqual(await rt.cp(null), false);
            assert.strictEqual(await rt.cp(123), false);

            let clipText = null;
            b1.navigator = { clipboard: { writeText: async v => { clipText = v; } } };
            assert.strictEqual(await rt.cp('hello'), true);
            assert.strictEqual(clipText, 'hello');

            // Fallback path with readOnly/aria-hidden/tabIndex=-1 textarea, setSelectionRange, and focus restoration
            let restoredFocusOpts = null, createdTa = null, execOk = true, selRange = null, taAttrs = {};
            const prevFocus = { focus: opts => { restoredFocusOpts = opts; } };
            b1.navigator = { clipboard: { writeText: async () => { throw new Error('denied'); } } };
            b1.document.activeElement = prevFocus;
            b1.document.body = { append: el => { createdTa = el; } };
            b1.document.createElement = tag => ({
              tag,
              value: '',
              readOnly: false,
              tabIndex: 0,
              setAttribute: (k, v) => { taAttrs[k] = v; },
              style: { cssText: '' },
              select: () => {},
              setSelectionRange: (a, b) => { selRange = [a, b]; },
              remove: () => { createdTa.removed = true; },
            });
            b1.document.execCommand = cmd => cmd === 'copy' && execOk;
            assert.strictEqual(await rt.cp('fallback-text'), true);
            assert.strictEqual(createdTa.readOnly, true);
            assert.strictEqual(createdTa.tabIndex, -1);
            assert.strictEqual(taAttrs['aria-hidden'], 'true');
            assert.deepStrictEqual(selRange, [0, 'fallback-text'.length]);
            assert.strictEqual(createdTa.style.cssText, 'position:fixed;inset-block-start:0;opacity:0;pointer-events:none');
            assert.strictEqual(createdTa.removed, true);
            assert.strictEqual(restoredFocusOpts.preventScroll, true);
            assert.strictEqual(Object.keys(restoredFocusOpts).length, 1);
            execOk = false;
            assert.strictEqual(await rt.cp('fallback-fail'), false);

            // Throwing ta.select() inside try still removes textarea and restores focus
            let throwSelectFocus = null, throwRemoved = false;
            const prevThrowFocus = { focus: opts => { throwSelectFocus = opts; } };
            b1.document.activeElement = prevThrowFocus;
            b1.document.createElement = tag => ({
              tag,
              value: '',
              readOnly: false,
              style: { cssText: '' },
              select: () => { throw new Error('select boom'); },
              remove: () => { throwRemoved = true; },
            });
            assert.strictEqual(await rt.cp('fallback-throw'), false);
            assert.strictEqual(throwRemoved, true);
            assert.strictEqual(throwSelectFocus.preventScroll, true);

            // CopyCodeButton React harness: state 0 -> 1 -> repeat (\u00A0) -> timeout -> 2 -> isolated fallback -> unmount cleanup
            const cbHooks = [], cbCleanups = [];
            let cbIdx = 0, cbTimerId = 0, cbPendingFn = null;
            const clearedTimers = [];
            const cbBox = {
              __w3sAkira: { g: () => true, cp: async () => true },
              o: '',
              t: { jsx: (t, p) => ({ t, p }), jsxs: (t, p) => ({ t, p }) },
              s: { cn: (...a) => a.filter(Boolean).join(' ') },
              n: {
                useRef: v => { if (!(cbIdx in cbHooks)) cbHooks[cbIdx] = { current: v }; return cbHooks[cbIdx++]; },
                useState: init => {
                  const i = cbIdx++;
                  if (!(i in cbHooks)) cbHooks[i] = [init, v => { cbHooks[i][0] = typeof v === 'function' ? v(cbHooks[i][0]) : v; }];
                  return cbHooks[i];
                },
                useEffect: (fn) => { if (cbCleanups.length === 0) cbCleanups.push(fn()); },
              },
              setTimeout: (fn) => { cbPendingFn = fn; return ++cbTimerId; },
              clearTimeout: (id) => { if (id) clearedTimers.push(id); },
            };
            cbBox.globalThis = cbBox;
            vm.runInNewContext(${quoteJs(codePanelFn)} + '; globalThis.__CodePanel = d;', cbBox);
            const renderPanel = () => { cbIdx = 0; return cbBox.__CodePanel({ children: 'x', label: 'JS', copyText: 'const a = 1;' }); };
            let pTree = renderPanel();
            const getBtn = tr => findNodes(tr, x => x.t === 'button')[0];
            const getSr = tr => findNodes(tr, x => x.t === 'span' && x.p?.role === 'status')[0];
            assert.strictEqual(getBtn(pTree).p.children, 'COPY');
            assert.strictEqual(getBtn(pTree).p['aria-label'], 'COPY JS');
            assert.strictEqual(getBtn(pTree).p['data-copied'], undefined);
            assert.strictEqual(getSr(pTree).p['aria-live'], 'polite');
            assert.strictEqual(getSr(pTree).p.children, '');
            getBtn(pTree).p.onClick();
            await new Promise(r => setImmediate(r));
            pTree = renderPanel();
            assert.strictEqual(getBtn(pTree).p.children, 'COPIED');
            assert.strictEqual(getBtn(pTree).p['aria-label'], 'COPIED JS');
            assert.strictEqual(getBtn(pTree).p['data-copied'], '');
            assert.strictEqual(getSr(pTree).p.children, 'Copied');

            // Repeat click clears previous timer and appends NBSP to prevent VoiceOver deduplication
            getBtn(pTree).p.onClick();
            await new Promise(r => setImmediate(r));
            pTree = renderPanel();
            assert.strictEqual(clearedTimers.includes(1), true);
            assert.strictEqual(getSr(pTree).p.children, 'Copied\u00A0');
            cbPendingFn();
            pTree = renderPanel();
            assert.strictEqual(getBtn(pTree).p.children, 'COPY');
            assert.strictEqual(getSr(pTree).p.children, '');

            // Failure path
            cbBox.__w3sAkira.cp = async () => false;
            getBtn(pTree).p.onClick();
            await new Promise(r => setImmediate(r));
            pTree = renderPanel();
            assert.strictEqual(getBtn(pTree).p.children, 'FAILED');
            assert.strictEqual(getBtn(pTree).p['data-failed'], '');
            assert.strictEqual(getSr(pTree).p.children, 'Copy failed');

            // Isolated fallback without __w3sAkira.cp uses navigator.clipboard.writeText cleanly
            let directClip = null;
            cbBox.__w3sAkira = null;
            cbBox.navigator = { clipboard: { writeText: async t => { directClip = t; } } };
            pTree = renderPanel();
            getBtn(pTree).p.onClick();
            await new Promise(r => setImmediate(r));
            pTree = renderPanel();
            assert.strictEqual(directClip, 'const a = 1;');
            assert.strictEqual(getBtn(pTree).p.children, 'COPIED');

            // Fallback innerText path trims leading/trailing whitespace when copyText is omitted
            let copiedTrimmed = null;
            cbBox.__w3sAkira = { g: () => true, cp: async t => { copiedTrimmed = t; return true; } };
            cbHooks[0].current = { querySelector: () => ({ innerText: '  const x = 1;  \n' }) };
            cbIdx = 0;
            pTree = cbBox.__CodePanel({ children: 'x', label: 'JS' });
            getBtn(pTree).p.onClick();
            await new Promise(r => setImmediate(r));
            assert.strictEqual(copiedTrimmed, 'const x = 1;');

            // Unmount clears active timeout
            cbCleanups[0]();
            assert.strictEqual(clearedTimers.includes(cbTimerId), true);
            """.trimIndent(),
        )
    }

    @Test
    fun `Settings modal preserves fallback ref stability, hardens JSON import, and guards async copy against mid-copy close`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val settingsChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}settings.js")

        runNodeVmTest(
            """
            const settingsHooks = [];
            let sIdx = 0;
            const seenSettingsSub = [], seenSettingsSnap = [];
            const sBox = {
              a: { useRouter: () => ({ push: () => {} }) },
              b: { useTheme: () => ({ themePreference: 'dark', setTheme: () => {} }) },
              c: { useW3SConfig: () => ({ stage: 'prod' }) },
              d: { isDebugToolsEnv: () => false },
              R: {
                useRef: v => { if (!(sIdx in settingsHooks)) settingsHooks[sIdx] = { current: v }; return settingsHooks[sIdx++]; },
                useState: init => {
                  const idx = sIdx++;
                  if (!(idx in settingsHooks)) settingsHooks[idx] = [init, next => {
                    assert.strictEqual(sBox.__inStateUpdater, false, 'React state updaters must be pure (no nested setState)');
                    if (typeof next === 'function') {
                      sBox.__inStateUpdater = true;
                      try { settingsHooks[idx][0] = next(settingsHooks[idx][0]); } finally { sBox.__inStateUpdater = false; }
                    } else {
                      settingsHooks[idx][0] = next;
                    }
                  }];
                  return settingsHooks[idx];
                },
                useSyncExternalStore: (sub, snap) => { seenSettingsSub.push(sub); seenSettingsSnap.push(snap); return snap(); },
              },
              __inStateUpdater: false,
              C: { Capacitor: { isNativePlatform: () => false } },
              H: { subscribeHaptics: () => () => {}, getHapticsEnabled: () => false, selectionHaptic: () => {} },
              j: { jsx: (t, p) => ({ t, p }), jsxs: (t, p) => ({ t, p }) },
              B: { redirectWebToPathfinderBilling: () => false },
              I: { ChevronRightIcon: 'Chev' },
              V: 'Ver',
              M: { FullPageModal: 'Modal' },
              cls: 'btn', st: {}, tcls: 'txt',
            };
            sBox.globalThis = sBox;
            vm.runInNewContext(${quoteJs(settingsChunk)} + '; globalThis.__SettingsK = K;', sBox);
            const renderSettings = () => { sIdx = 0; return sBox.__SettingsK({ onOpenModal: () => {} }); };

            renderSettings();
            renderSettings();
            // Index 0,2 include subscribeHaptics; index 1,3 are __akiraRt
            assert.strictEqual(seenSettingsSub[1], seenSettingsSub[3], 'Settings fallback sub must stay referentially stable');
            assert.strictEqual(seenSettingsSnap[1], seenSettingsSnap[3], 'Settings fallback snap must stay referentially stable');

            let savedImport = null;
            let resolveCopy = null;
            sBox.__w3sAkira = {
              g: () => true,
              v: (k, f) => f,
              s: v => { savedImport = v; },
              r: () => {},
              snap: () => ({}),
              sub: () => () => {},
              def: () => true,
              cp: () => new Promise(r => { resolveCopy = r; }),
            };
            let tree = renderSettings();
            const openModal = () => {
              const btn = findNodes(tree, n => n.t === 'button' && findNodes(n, c => c.p?.children === 'W3Schools patches').length > 0)[0];
              btn.p.onClick();
              tree = renderSettings();
            };
            const closeModal = () => {
              const modal = findNodes(tree, n => n.t === 'Modal')[0];
              modal.p.onClose();
              tree = renderSettings();
            };

            openModal();
            // Persistent status live region must already be mounted before any message appears
            const footerLiveRegion = findNodes(tree, n => n.t === 'div' && n.p?.role === 'status' && n.p?.['aria-live'] === 'polite');
            assert.strictEqual(footerLiveRegion.length, 1, 'Settings modal footer must mount persistent status live region');

            // Repeat identical status announcements append NBSP so screen readers re-announce
            const resetBtn = findNodes(tree, n => n.t === 'button' && n.p?.children === 'Reset defaults')[0];
            resetBtn.p.onClick();
            tree = renderSettings();
            assert.strictEqual(findNodes(tree, n => n.t === 'p' && n.p?.children === 'Already at build defaults.').length, 1);
            resetBtn.p.onClick();
            tree = renderSettings();
            assert.strictEqual(findNodes(tree, n => n.t === 'p' && n.p?.children === 'Already at build defaults.\u00A0').length, 1);

            // Export copy while open announces success
            findNodes(tree, n => n.t === 'button' && n.p?.children === 'Export')[0].p.onClick();
            resolveCopy(true);
            await new Promise(r => setImmediate(r));
            tree = renderSettings();
            assert.strictEqual(findNodes(tree, n => n.t === 'p' && n.p?.children === 'Copied settings JSON to clipboard.').length, 1);

            // Closing modal mid-copy must NOT write stale status message when reopened
            findNodes(tree, n => n.t === 'button' && n.p?.children === 'Export')[0].p.onClick();
            const staleResolve = resolveCopy;
            closeModal();
            staleResolve(true);
            await new Promise(r => setImmediate(r));
            openModal();
            assert.strictEqual(findNodes(tree, n => n.t === 'p' && n.p?.children === 'Copied settings JSON to clipboard.').length, 0, 'Closed mid-copy must not leave stale status on reopen');

            // Closing and immediately reopening before previous copy settles must also ignore stale promise
            findNodes(tree, n => n.t === 'button' && n.p?.children === 'Debug info')[0].p.onClick();
            const staleDebugResolve = resolveCopy;
            closeModal();
            openModal();
            staleDebugResolve(true);
            await new Promise(r => setImmediate(r));
            tree = renderSettings();
            assert.strictEqual(findNodes(tree, n => n.t === 'p' && n.p?.children === 'Copied debug info to clipboard.').length, 0, 'Stale copy from previous open session must be ignored after reopen');

            // Import panel a11y, draft clearing, and prototype-hardened JSON import
            const importToggle = findNodes(tree, n => n.t === 'button' && n.p?.children === 'Import')[0];
            assert.strictEqual(importToggle.p['aria-expanded'], false);
            importToggle.p.onClick();
            tree = renderSettings();
            let textarea = findNodes(tree, n => n.t === 'textarea')[0];
            assert.strictEqual(textarea.p['aria-label'], 'Settings JSON to import');
            assert.strictEqual(textarea.p.spellCheck, false);
            assert.strictEqual(textarea.p.autoComplete, 'off');
            textarea.p.onChange({ target: { value: 'stale-draft' } });
            tree = renderSettings();
            findNodes(tree, n => n.t === 'button' && n.p?.children === 'Import')[0].p.onClick();
            tree = renderSettings();
            findNodes(tree, n => n.t === 'button' && n.p?.children === 'Import')[0].p.onClick();
            tree = renderSettings();
            textarea = findNodes(tree, n => n.t === 'textarea')[0];
            assert.strictEqual(textarea.p.value, '', 'Toggling Import closed must clear draft text');
            textarea.p.onChange({ target: { value: '{"__proto__":{"polluted":true},"constructor":"bad","prototype":"bad","unlimitedEnergy":false,"unknownKey":true}' } });
            tree = renderSettings();
            const applyJsonBtn = findNodes(tree, n => n.t === 'button' && n.p?.children === 'Apply JSON')[0];
            applyJsonBtn.p.onClick();
            assert.deepStrictEqual(Array.from(Object.keys(savedImport)), ['unlimitedEnergy']);
            assert.strictEqual(savedImport.unlimitedEnergy, false);
            assert.strictEqual(({}).polluted, undefined);
            """.trimIndent(),
        )
    }

    @Test
    fun `QuizStudyHelper runtime resolves activity answers and manages bounded duel cache safely`() {
        val fullBoot = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val helperBoot = AkiraRuntime.bootstrapScript(
            snippets = listOf(quizStudyHelperBootstrapSnippet()),
        )

        runNodeVmTest(
            """
            // 1. Lazy duel cache init: fullBootstrapScript() must not eagerly read duel cache key
            reads = 0; store = {};
            const { box: bFull } = mkBox();
            vm.runInNewContext(${quoteJs(fullBoot)}, bFull);
            assert.strictEqual(reads, 1, 'Expected reads === 1 immediately after fullBootstrapScript()');
            assert.strictEqual(typeof bFull.__w3sAkira.actAns, 'function');
            assert.strictEqual(typeof bFull.__w3sAkira.duel?.get, 'function');

            // 2. Isolated bootstrap with quizStudyHelperBootstrapSnippet() does zero localStorage reads eagerly
            reads = 0; store = {};
            const { box, listeners } = mkBox();
            vm.runInNewContext(${quoteJs(helperBoot)}, box);
            assert.strictEqual(reads, 0, 'Expected zero eager localStorage reads from quizStudyHelperBootstrapSnippet');

            const rt = box.__w3sAkira;

            // --- actAns: multiple_choice ---
            assert.strictEqual(
              rt.actAns({ taskType: 'multiple_choice', allowMultiple: false, correctOptionIndexes: [2], options: ['a', 'b', 'c'] }),
              2,
            );
            const mcMulti = rt.actAns({ taskType: 'multiple_choice', allowMultiple: true, correctOptionIndexes: [0, 2], options: ['a', 'b', 'c'] });
            assert.strictEqual(Array.isArray(mcMulti), true);
            assert.deepStrictEqual(Array.from(mcMulti), [0, 2]);
            assert.strictEqual(
              rt.actAns({ taskType: 'multiple_choice', allowMultiple: false, correctOptionIndexes: [9], options: ['a', 'b', 'c'] }),
              null,
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'multiple_choice', allowMultiple: false, options: ['a', 'b', 'c'] }),
              null,
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'multiple_choice', allowMultiple: true, correctOptionIndexes: [0, 9], options: ['a', 'b', 'c'] }),
              null,
            );

            // --- actAns: guess_the_output & spot_the_error ---
            assert.strictEqual(
              rt.actAns({ taskType: 'guess_the_output', correctOptionIndexes: [1], options: ['x', 'y'] }),
              1,
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'spot_the_error', correctOptionIndexes: [1], options: ['x', 'y'] }),
              1,
            );

            // --- actAns: locate_error_line ---
            assert.deepStrictEqual(
              { ...rt.actAns({ taskType: 'locate_error_line', lineNumberWithError: 3, codeWithError: 'a\nb\nc' }) },
              { lineNumber: 3 },
            );
            assert.deepStrictEqual(
              { ...rt.actAns({ taskType: 'locate_error_line', lineNumberWithError: 2 }) },
              { lineNumber: 2 },
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'locate_error_line', lineNumberWithError: 0, codeWithError: 'a\nb\nc' }),
              null,
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'locate_error_line', lineNumberWithError: 9, codeWithError: 'a\nb\nc' }),
              null,
            );

            // --- actAns: fill_in_the_blank ---
            const fitbExplicit = rt.actAns({
              taskType: 'fill_in_the_blank',
              blanks: [{ correctOptionIndex: 1 }, { acceptedAnswers: ['let'] }],
              options: ['var', 'const'],
            });
            assert.strictEqual(Array.isArray(fitbExplicit), true);
            assert.deepStrictEqual(Array.from(fitbExplicit), ['const', 'let']);
            const fitbImplicit = rt.actAns({
              taskType: 'fill_in_the_blank',
              blanks: [{}, {}],
              options: ['a', 'b'],
            });
            assert.strictEqual(Array.isArray(fitbImplicit), true);
            assert.deepStrictEqual(Array.from(fitbImplicit), ['a', 'b']);
            assert.strictEqual(
              rt.actAns({
                taskType: 'fill_in_the_blank',
                blanks: [{}],
                options: ['a', 'b'],
              }),
              null,
            );
            assert.strictEqual(
              rt.actAns({
                taskType: 'fill_in_the_blank',
                blanks: [{ acceptedAnswers: ['   '] }],
                options: ['a', 'b'],
              }),
              null,
            );

            // --- actAns: refactor_code ---
            assert.deepStrictEqual(
              {
                ...rt.actAns({
                  taskType: 'refactor_code',
                  correctRefactoredCodeOptionIndex: 1,
                  suggestedRefactoredCodeOptions: ['a', 'b'],
                }),
              },
              { optionIndex: 1 },
            );
            assert.strictEqual(
              rt.actAns({
                taskType: 'refactor_code',
                suggestedRefactoredCodeOptions: ['a', 'b'],
              }),
              null,
            );
            assert.strictEqual(
              rt.actAns({
                taskType: 'refactor_code',
                correctRefactoredCodeOptionIndex: -1,
                suggestedRefactoredCodeOptions: ['a', 'b'],
              }),
              null,
            );

            // --- actAns: coding_challenge & free_text ---
            assert.strictEqual(
              rt.actAns({ taskType: 'coding_challenge', suggestedSolution: 'return 1;' }),
              'return 1;',
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'free_text', suggestedSolution: 'return 1;' }),
              'return 1;',
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'coding_challenge', suggestedSolution: '   ' }),
              null,
            );
            assert.strictEqual(
              rt.actAns({ taskType: 'free_text', suggestedSolution: '   ' }),
              null,
            );

            // --- actAns: unknown / null ---
            assert.strictEqual(rt.actAns({ taskType: 'unknown_type' }), null);
            assert.strictEqual(rt.actAns(null), null);
            assert.strictEqual(rt.actAns(undefined), null);

            // --- duel: set / get by qId and secondary normalized content hash ---
            const q1 = { qId: 'd1', type: 'mcq', prompt: 'P', code: 'C', options: ['a', 'b'] };
            assert.strictEqual(rt.duel.set(q1, 1), true);
            assert.strictEqual(rt.duel.get(q1), 1);
            assert.strictEqual(
              rt.duel.get({ qId: 'd2', type: 'mcq', prompt: 'P', code: 'C', options: ['a', 'b'] }),
              1,
            );

            // --- duel: bounds check ---
            assert.strictEqual(
              rt.duel.get({ qId: 'd1', type: 'mcq', options: ['only-one'] }),
              null,
            );
            const loc2 = { qId: 'loc1', type: 'locate-error-line', prompt: 'Find err', code: 'a\nb' };
            assert.strictEqual(rt.duel.set(loc2, 1), true);
            assert.strictEqual(rt.duel.get(loc2), 1);
            assert.strictEqual(rt.duel.set(loc2, 2), false);
            const loc3 = { qId: 'loc2', type: 'locate-error-line', prompt: 'Find err 3', code: 'a\nb\nc' };
            assert.strictEqual(rt.duel.set(loc3, 2), true);
            assert.strictEqual(rt.duel.get({ qId: 'loc2', type: 'locate-error-line', prompt: 'Find err 3', code: 'a\nb' }), null);

            // --- duel: corrupt JSON + storage event recovery + prototype safety ---
            store['w3s-akira-duel-cache'] = '{corrupt-json';
            listeners.storage({ key: 'w3s-akira-duel-cache' });
            assert.strictEqual(rt.duel.get(q1), null);
            assert.strictEqual(rt.duel.set(q1, 0), true);
            assert.strictEqual(rt.duel.get(q1), 0);

            store['w3s-akira-duel-cache'] = '{"__proto__":{"polluted":true},"constructor":0,"prototype":0,"q:safe":1}';
            listeners.storage({ key: 'w3s-akira-duel-cache' });
            assert.strictEqual(rt.duel.get({ qId: 'safe', type: 'mcq', options: ['a', 'b'] }), 1);
            assert.strictEqual(({}).polluted, undefined);
            assert.strictEqual(rt.duel.get({ qId: '__proto__', type: 'mcq', options: ['a', 'b'] }), null);
            assert.strictEqual(rt.duel.get({ qId: 'constructor', type: 'mcq', options: ['a', 'b'] }), null);

            // --- duel: QuotaExceededError does not throw ---
            const origSetItem = box.localStorage.setItem;
            box.localStorage.setItem = () => {
              const err = new Error('QuotaExceededError');
              err.name = 'QuotaExceededError';
              throw err;
            };
            assert.doesNotThrow(() => {
              rt.duel.set({ qId: 'quota-q', type: 'mcq', prompt: 'Q', options: ['a', 'b'] }, 1);
            });
            box.localStorage.setItem = origSetItem;

            // --- duel: clear() + 2000-entry bounded FIFO eviction ---
            rt.duel.clear();
            assert.strictEqual(rt.duel.get(q1), null);
            for (let i = 0; i < 2005; i++) {
              rt.duel.set(
                { qId: 'id-' + i, type: 'mcq', prompt: 'Prompt ' + i, code: 'Code ' + i, options: ['a', 'b'] },
                i % 2,
              );
            }
            const persisted = JSON.parse(store['w3s-akira-duel-cache']);
            assert.ok(Object.keys(persisted).length <= 2000, 'Expected duel cache persisted keys <= 2000, got ' + Object.keys(persisted).length);
            assert.strictEqual(
              rt.duel.get({ qId: 'id-0', type: 'mcq', prompt: 'Prompt 0', code: 'Code 0', options: ['a', 'b'] }),
              null,
              'Oldest entry must be evicted',
            );
            assert.strictEqual(
              rt.duel.get({ qId: 'id-2004', type: 'mcq', prompt: 'Prompt 2004', code: 'Code 2004', options: ['a', 'b'] }),
              0,
              'Newest entry must be retained',
            );
            """.trimIndent(),
        )
    }

    @Test
    fun `QuizStudyHelper Lesson Player handles all types, empty correctAnswers, blank fallback, slot focus clear, and wrong-state fill`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val quizChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}quiz.js")

        runNodeVmTest(
            """
            reads = 0; store = {};
            const { box } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, box);
            const rt = box.__w3sAkira;

            const calls = [];
            box.f = { jsx: (t, p) => ({ t, p }), jsxs: (t, p) => ({ t, p }) };
            box.g = v => calls.push(['g', v]);
            box.P = v => calls.push(['P', Array.from(v)]);
            box.w = v => calls.push(['w', Array.from(v)]);
            box._ = v => calls.push(['_', Array.from(v)]);
            box.W = v => calls.push(['W', v]);
            box.U = v => calls.push(['U', v]);
            box.E = v => calls.push(['E', v]);
            box.B = v => calls.push(['B', v]);
            box.e0 = () => { calls.push(['e0']); box.g(null); };
            box.e7 = () => calls.push(['e7']);
            box.F = null;
            box.e9 = 'Because...';
            box.N = { current: [] };
            box.Z = ['draft'];
            box.tO = 'disabled';
            box.j = false;
            box.eJ = false;
            box.A = false;
            box.ef = { type: 'multiple-choice', correctAnswers: [], correctAnswer: 2, options: ['a', 'b', 'c'] };
            box.iI = () => [];

            vm.runInNewContext(${quoteJs(quizChunk)}, box);

            const renderPlayer = () => {
              const el = box.Player();
              const footerTree = box.eT(el.p);
              return { props: el.p, footerTree };
            };

            // 1. multiple-choice with empty correctAnswers: [] and correctAnswer: 2 calls g(2), NOT P([])
            calls.length = 0;
            box.tO = 'disabled';
            box.j = false;
            box.A = false;
            box.ef = { type: 'multiple-choice', correctAnswers: [], correctAnswer: 2, options: ['a', 'b', 'c'] };
            let r = renderPlayer();
            assert.strictEqual(typeof r.props.onShowAnswer, 'function');
            assert.strictEqual(findNodes(r.footerTree, n => n.t === 'span' && n.p?.children === 'Fill answer').length, 1);
            r.props.onShowAnswer();
            assert.deepStrictEqual(calls, [['g', 2]]);

            // 2. multiple-choice with non-empty correctAnswers: [0, 2] calls P([0, 2])
            calls.length = 0;
            box.ef = { type: 'multiple-choice', correctAnswers: [0, 2], options: ['a', 'b', 'c'] };
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['P', [0, 2]]]);

            // 3. locate-error-line, spot-the-error, put-in-order
            calls.length = 0;
            box.ef = { type: 'locate-error-line', correctAnswer: 3 };
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['g', 3]]);

            calls.length = 0;
            box.ef = { type: 'spot-the-error', correctTokenIndex: 4 };
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['g', 4]]);

            calls.length = 0;
            box.ef = { type: 'put-in-order', correctOrder: ['a', 'b'] };
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['w', ['a', 'b']]]);

            // 4. fill-in-blank with short iI result fills via blank fallback AND calls W(null)
            calls.length = 0;
            box.ef = {
              type: 'fill-in-blank',
              options: ['let', 'const'],
              blanks: [{ correctOptionIndex: 0 }, { correctOptionIndex: 1 }],
            };
            box.iI = () => ['let'];
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['_', ['let', 'const']], ['W', null]]);

            // 5. Post-submit wrong state (j = true): clears hasChecked U(false) + E(false) and fills answer without Try again wipe
            calls.length = 0;
            box.tO = 'wrong';
            box.j = true;
            box.A = false;
            box.ef = { type: 'multiple-choice', correctAnswers: [], correctAnswer: 1, options: ['a', 'b'] };
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['U', false], ['E', false], ['g', 1]]);

            calls.length = 0;
            box.ef = {
              type: 'fill-in-blank',
              options: ['let', 'const'],
              blanks: [{ correctOptionIndex: 0 }, { correctOptionIndex: 1 }],
            };
            box.iI = () => ['let'];
            renderPlayer().props.onShowAnswer();
            assert.deepStrictEqual(calls, [['U', false], ['E', false], ['_', ['let', 'const']], ['W', null]]);

            // 6. Toggle quizStudyHelper OFF: pre-submit bar hidden and onShowAnswer falls back to stock fill-in-blank && options.length === 0 only
            rt.s({ quizStudyHelper: false });
            box.tO = 'disabled';
            box.j = false;
            box.ef = { type: 'multiple-choice', correctAnswers: [], correctAnswer: 1, options: ['a', 'b'] };
            r = renderPlayer();
            assert.strictEqual(r.props.onShowAnswer, undefined);
            assert.strictEqual(findNodes(r.footerTree, n => n.t === 'span' && n.p?.children === 'Fill answer').length, 0);

            box.ef = { type: 'fill-in-blank', options: ['let', 'const'], blanks: [{ correctOptionIndex: 0 }] };
            assert.strictEqual(renderPlayer().props.onShowAnswer, undefined);

            box.ef = { type: 'fill-in-blank', options: [], blanks: [{ acceptedAnswers: ['let'] }] };
            r = renderPlayer();
            assert.strictEqual(typeof r.props.onShowAnswer, 'function');
            assert.strictEqual(findNodes(r.footerTree, n => n.t === 'span' && n.p?.children === 'Fill answer').length, 0);
            """.trimIndent(),
        )
    }

    @Test
    fun `QuizStudyHelper Activity Player fills all task types, resets FAILED state, guards missing keys, and fixes showLearnWhy`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val quizChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}quiz.js")

        runNodeVmTest(
            """
            reads = 0; store = {};
            const { box } = mkBox();
            vm.runInNewContext(${quoteJs(bootOn)}, box);
            const rt = box.__w3sAkira;

            box.f = { jsx: (t, p) => ({ t, p }), jsxs: (t, p) => ({ t, p }), Fragment: 'Fragment' };
            box.Qe = 'Qe';
            box.eY = { FixedFooter: 'FixedFooter' };
            box.e_ = { ExplanationDrawer: 'ExplanationDrawer' };
            vm.runInNewContext(${quoteJs(quizChunk)}, box);

            const normalizeVal = v => {
              if (Array.isArray(v)) return Array.from(v);
              if (v && typeof v === 'object') return { ...v };
              return v;
            };

            const calls = [];
            const renderQi = overrides => {
              calls.length = 0;
              const props = {
                h: { taskType: 'multiple_choice', allowMultiple: false, correctOptionIndexes: [1], options: ['a', 'b'] },
                r: { selector: 'sel' },
                d: null,
                b: v => calls.push(['b', normalizeVal(v)]),
                u: undefined,
                p: false,
                s: false,
                g: false,
                A: v => calls.push(['A', v]),
                X: () => calls.push(['X']),
                J: false,
                q: false,
                U: () => {},
                I: 'disabled',
                L: () => calls.push(['L']),
                k: () => calls.push(['k']),
                Z: () => calls.push(['Z']),
                ${'$'}: false,
                G: false,
                N: undefined,
                H: 'js',
                D: 10,
                e: { mode: 'quest' },
                ...overrides,
              };
              const tree = box.Qi(props);
              const footerCall = findNodes(tree, n => n.t === box.eT)[0];
              assert.ok(footerCall, 'Qi must render eT footer');
              const footerTree = box.eT(footerCall.p);
              return { footerProps: footerCall.p, footerTree };
            };

            // 1. Pre-submit multiple_choice renders Fill answer and calls b(1) (not X())
            let r = renderQi({});
            assert.strictEqual(typeof r.footerProps.onShowAnswer, 'function');
            const fillBtn1 = findNodes(r.footerTree, n => n.t === 'button' && findNodes(n, c => c.t === 'span' && c.p?.children === 'Fill answer').length === 1);
            assert.strictEqual(fillBtn1.length, 1);
            fillBtn1[0].p.onClick();
            assert.deepStrictEqual(calls, [['b', 1]]);

            // 2. locate_error_line
            r = renderQi({ h: { taskType: 'locate_error_line', lineNumberWithError: 2, codeWithError: 'x\ny' } });
            r.footerProps.onShowAnswer();
            assert.deepStrictEqual(calls, [['b', { lineNumber: 2 }]]);

            // 3. fill_in_the_blank
            r = renderQi({ h: { taskType: 'fill_in_the_blank', blanks: [{ correctOptionIndex: 0 }], options: ['def'] } });
            r.footerProps.onShowAnswer();
            assert.deepStrictEqual(calls, [['b', ['def']]]);

            // 4. refactor_code
            r = renderQi({ h: { taskType: 'refactor_code', correctRefactoredCodeOptionIndex: 0, suggestedRefactoredCodeOptions: ['ok'] } });
            r.footerProps.onShowAnswer();
            assert.deepStrictEqual(calls, [['b', { optionIndex: 0 }]]);

            // 5. Post-submit FAILED: eT renders Show answer; clicking calls A(false), X(), b(ans) in exact order
            r = renderQi({ u: 'FAILED', I: 'wrong' });
            const showBtn = findNodes(r.footerTree, n => n.t === 'button' && n.p?.children === 'Show answer');
            assert.strictEqual(showBtn.length, 1);
            showBtn[0].p.onClick();
            assert.deepStrictEqual(calls, [['A', false], ['X'], ['b', 1]]);

            // 6. Missing answer keys: onShowAnswer is undefined and Fill answer is NOT rendered
            r = renderQi({ h: { taskType: 'multiple_choice', allowMultiple: false, correctOptionIndexes: undefined, options: ['a', 'b'] } });
            assert.strictEqual(r.footerProps.onShowAnswer, undefined);
            assert.strictEqual(findNodes(r.footerTree, n => n.t === 'span' && n.p?.children === 'Fill answer').length, 0);

            // 7. Review / succeeded / skipped / submitting states: onShowAnswer is undefined
            assert.strictEqual(renderQi({ s: true }).footerProps.onShowAnswer, undefined);
            assert.strictEqual(renderQi({ u: 'SUCCEEDED', I: 'correct' }).footerProps.onShowAnswer, undefined);
            assert.strictEqual(renderQi({ u: 'SKIPPED', I: 'correct' }).footerProps.onShowAnswer, undefined);
            assert.strictEqual(renderQi({ g: true }).footerProps.onShowAnswer, undefined);

            // 8. showLearnWhy: false when N is undefined, true when non-empty; reverts to true + no onShowAnswer when toggled OFF
            assert.strictEqual(renderQi({ N: undefined }).footerProps.showLearnWhy, false);
            assert.strictEqual(renderQi({ N: 'Explanation text' }).footerProps.showLearnWhy, true);

            rt.s({ quizStudyHelper: false });
            r = renderQi({ N: undefined });
            assert.strictEqual(r.footerProps.showLearnWhy, true);
            assert.strictEqual(r.footerProps.onShowAnswer, undefined);
            assert.strictEqual(findNodes(r.footerTree, n => n.t === 'span' && n.p?.children === 'Fill answer').length, 0);
            """.trimIndent(),
        )
    }

    @Test
    fun `QuizStudyHelper Battle Area records server correctIndex, highlights known answers, previews drag-drop, and supports 1-tap fill`() {
        val report = JsChunkEngineTest.applyAllProductionRules()
        val bootOn = JsChunkEngineTest.fullBootstrapScript(startEnabled = true)
        val duelChunk = report.modifiedChunks.getValue("${CHUNKS_PREFIX}duel.js")

        runNodeVmTest(
            """
            reads = 0; store = {};
            const { box } = mkBox();
            vm.createContext(box);
            vm.runInContext(${quoteJs(bootOn)}, box);
            const rt = box.__w3sAkira;

            let nextSubmitResult = { correct: false, correctIndex: 2, xp: 0, explanation: 'why' };
            box.l = { memo: fn => fn };
            box.a = { jsx: (t, p) => ({ t, p }), jsxs: (t, p) => ({ t, p }), Fragment: 'Fragment' };
            box.x = { cn: (...cls) => cls.filter(Boolean).join(' ') };
            box.eL = 'LocateErrorLine';
            box.eI = { QuestionCodeBlock: 'QuestionCodeBlock' };
            box.ek = { OptionCard: 'OptionCard' };
            box.eN = { ExplanationDrawer: 'ExplanationDrawer' };
            box.W = { successHaptic: () => {}, errorHaptic: () => {} };
            box.C = { matchId: 'match-1' };
            box.z = 0;
            box.A = null;
            box.B = () => {};
            box.es = () => {};
            box.${'$'} = fn => fn([]);
            box.e = { submitAnswer: async () => nextSubmitResult };

            vm.runInContext(${quoteJs(duelChunk)}, box);
            const { eD, e${'$'}, ei } = vm.runInContext('({ eD, e${'$'}, ei })', box);

            const renderDuel = ({ question, picked = null, answered = null, busy = false, onPick = () => {} }) => {
              const shellTree = e${'$'}({ t: question, n: picked, o: answered, d: busy, p: onPick, w: false, I: false, E: () => {}, v: () => {}, j: false, A: false });
              const cardTree = question ? eD({ question, picked, answered, busy, onPick }) : null;
              return { shellTree, cardTree };
            };

            const qMcq = { qId: 'dq1', type: 'mcq', prompt: 'Pick 3rd', code: 'let x = 1;', language: 'js', options: ['opt0', 'opt1', 'opt2'] };

            // 1. Unseen question: all options default, no Fill known answer bar
            let r = renderDuel({ question: qMcq });
            let cards = findNodes(r.cardTree, n => n.t === 'OptionCard');
            assert.deepStrictEqual(cards.map(c => c.p.state), ['default', 'default', 'default']);
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Fill known answer').length, 0);

            // 2. Submitting answer records server correctIndex in rt.duel
            box.A = qMcq;
            nextSubmitResult = { correct: false, correctIndex: 2, xp: 0, explanation: 'why' };
            await ei(0);
            assert.strictEqual(rt.duel.get(qMcq), 2);

            // 3. Re-encountering dq1 (and content-hash repeat dq1-repeat): highlights option 2, previews drag-drop, 1-tap fills
            const pickedCalls = [];
            r = renderDuel({ question: { ...qMcq, qId: 'dq1-repeat' }, onPick: idx => pickedCalls.push(idx) });
            cards = findNodes(r.cardTree, n => n.t === 'OptionCard');
            assert.deepStrictEqual(cards.map(c => c.p.state), ['default', 'default', 'correct']);
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Known: Option 3').length, 1);
            const fillBtn = findNodes(r.shellTree, n => n.t === 'button' && findNodes(n, c => c.t === 'span' && c.p?.children === 'Fill known answer').length === 1);
            assert.strictEqual(fillBtn.length, 1);
            fillBtn[0].p.onClick();
            assert.deepStrictEqual(pickedCalls, [2]);

            // Drag-drop preview substitutes known option into code.replace('___', ...)
            const qDrag = { qId: 'dd1', type: 'drag-drop', prompt: 'Fill blank', code: 'const x = ___;', language: 'js', options: ['10', '20', '30'] };
            rt.duel.set(qDrag, 2);
            r = renderDuel({ question: qDrag });
            const codeBlock = findNodes(r.cardTree, n => n.t === 'QuestionCodeBlock')[0];
            assert.strictEqual(codeBlock.p.code, 'const x = 30;');

            // 4. locate-error-line: Known: Line 2, 1-tap calls onPick(1), and eL stateOf(1) === 'correct'
            const qLoc = { qId: 'loc-duel', type: 'locate-error-line', prompt: 'Find bug', code: 'a\nb\nc', language: 'js' };
            rt.duel.set(qLoc, 1);
            pickedCalls.length = 0;
            r = renderDuel({ question: qLoc, onPick: idx => pickedCalls.push(idx) });
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Known: Line 2').length, 1);
            const locFillBtn = findNodes(r.shellTree, n => n.t === 'button' && findNodes(n, c => c.t === 'span' && c.p?.children === 'Fill known answer').length === 1);
            assert.strictEqual(locFillBtn.length, 1);
            locFillBtn[0].p.onClick();
            assert.deepStrictEqual(pickedCalls, [1]);
            const locComp = findNodes(r.cardTree, n => n.t === 'LocateErrorLine')[0];
            assert.strictEqual(locComp.p.stateOf(1), 'correct');
            assert.strictEqual(locComp.p.stateOf(0), 'default');

            // 5. Hidden when answered is truthy or busy is true
            r = renderDuel({ question: qMcq, answered: { correct: true, correctIndex: 2, picked: 2, xp: 10 } });
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Fill known answer').length, 0);
            r = renderDuel({ question: qMcq, busy: true });
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Fill known answer').length, 0);

            // 6. Toggle quizStudyHelper OFF: ei does not record, eD renders default, e$ hides Fill known answer bar
            rt.s({ quizStudyHelper: false });
            const qUnseenOff = { qId: 'dq-off', type: 'mcq', prompt: 'Off test', options: ['a', 'b'] };
            box.A = qUnseenOff;
            nextSubmitResult = { correct: true, correctIndex: 1, xp: 10, explanation: '' };
            await ei(1);
            assert.strictEqual(rt.duel.get(qUnseenOff), null, 'Toggling OFF must stop recording new duel answers');

            r = renderDuel({ question: qMcq });
            cards = findNodes(r.cardTree, n => n.t === 'OptionCard');
            assert.deepStrictEqual(cards.map(c => c.p.state), ['default', 'default', 'default']);
            assert.strictEqual(findNodes(r.shellTree, n => n.t === 'span' && n.p?.children === 'Fill known answer').length, 0);
            """.trimIndent(),
        )
    }
}
