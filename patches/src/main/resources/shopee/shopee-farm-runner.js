/*
 * Copyright (C) 2026 Nityanantan (https://github.com/nityanantan23/nity-mods)
 * Copyright (C) 2026 toidicakhia
 * Modified 2026-12-20 by toidicakhia (https://github.com/toidicakhia/morphe-app-patches): adapted for Shopee VN (com.shopee.vn), Farm-only scope, bilingual VI+EN Egret controls.
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
(function (options) {
    'use strict';

    function result(status, extra) {
        return Object.assign({ status: status }, extra || {});
    }

    if (location.origin !== 'https://games.shopee.vn' ||
        (location.pathname !== '/farm/' && location.pathname !== '/farm')) {
        return result('wrong_origin');
    }
    if (document.visibilityState !== 'visible') return result('not_visible');
    if (!options || !options.session || !options.farm) return result('disabled');
    if (!window.egret || !Array.isArray(window.egret_stages) || egret_stages.length !== 1) {
        return result('loading');
    }

    var state = window.__shopeeFarmRunner;
    if (!state || state.session !== options.session) {
        state = window.__shopeeFarmRunner = {
            session: options.session,
            water: 0,
            harvest: false,
            picker: false,
            selected: false,
            planted: false
        };
    }

    function visible(n) {
        if (!n || !n.stage) return false;
        for (var p = n; p; p = p.parent) {
            if (p.visible === false || p.alpha === 0) return false;
        }
        return true;
    }

    var nodes = [];
    var all = [];
    var overflow = false;

    function walk(n, depth) {
        if (!n || depth > 32 || all.length >= 5000) {
            overflow = true;
            return;
        }
        all.push(n);
        if (visible(n)) nodes.push(n);
        var children = n.$children || [];
        for (var i = 0; i < children.length; i++) {
            walk(children[i], depth + 1);
        }
    }

    walk(egret_stages[0], 0);
    if (overflow) return result('unknown_scene');

    var labels = nodes
        .filter(function (n) { return typeof n.text === 'string'; })
        .map(function (n) { return n.text.trim(); });

    var ATTENTION_MARKERS = [
        'phát hiện hoạt động bất thường',
        'unusual activity',
        'xác minh danh tính',
        'verify your identity',
        'captcha',
        'đăng nhập',
        'log in to shopee'
    ];
    for (var m = 0; m < labels.length; m++) {
        var lower = labels[m].toLowerCase();
        for (var k = 0; k < ATTENTION_MARKERS.length; k++) {
            if (lower.indexOf(ATTENTION_MARKERS[k]) !== -1) {
                return result('needs_attention');
            }
        }
    }

    var SEE_COINS_RE = /^(?:see\s+my\s+coins|xem\s+(?:shopee\s+)?xu(?:\s+của\s+tôi)?)$/i;
    var REWARD_RE = /^[\d.,]+\s*(?:shopee\s+)?(?:coins?|xu)$/i;
    if (labels.some(function (t) { return SEE_COINS_RE.test(t); })) {
        var reward = labels.find(function (t) { return REWARD_RE.test(t); });
        if (reward) return result('reward_confirmation', { reward: reward });
    }

    function unique(list) {
        return list.length === 1 ? list[0] : null;
    }

    function fire(button, action) {
        if (!visible(button) || button.enabled === false || !button.touchEnabled) {
            return result('control_unavailable');
        }
        if (options.dryRun) return result('planned', { action: action });
        var p = button.localToGlobal(button.width / 2, button.height / 2);
        var accepted = egret.TouchEvent.dispatchTouchEvent(
            button,
            egret.TouchEvent.TOUCH_TAP,
            true,
            true,
            p.x,
            p.y,
            0,
            false
        );
        return result(accepted ? 'action' : 'rejected', { action: action });
    }

    var CHOOSE_RE = /^(?:choose|chọn|trồng\s+ngay|plant\s+now|đổi\s+cây|change|xác\s+nhận|confirm)$/i;
    var PAID_RE = /(?:₫|\bvn[dđ](?=$|[\s.,;:!?)/])|\d\s*đ(?=$|[\s.,;:!?)/])|\brm\b|\bmua\b|\bbuy\b|\bpay\b|\bnạp\b)/i;
    var COIN_AMOUNT_RE = /^(\d+(?:[.,]\d{3})*)\s*(?:shopee\s+)?(?:coins?|xu)(?:\s+(?:or|hoặc)\s+.+)?$/i;
    var HARVEST_RE = /^(?:harvest(?:\s+now)?|thu\s+hoạch(?:\s+ngay)?)$/i;
    var PLANT_RE = /^(?:pick\s+new\s+seed|plant\s+new\s+seed|choose\s+seed|trồng\s+cây\s+mới!?|chọn\s+hạt\s+giống(?:\s+mới)?|trồng\s+ngay)$/i;

    var main = unique(nodes.filter(function (n) { return n.HarvestBtn && n.PlantBtn; }));
    var pop = unique(all.filter(function (n) { return n.name === 'popLayer'; }));
    var popOpen = !!pop && pop.$children && pop.$children.some(visible);

    // A seed picker is recognized by both its dedicated list/Choose controls and item names.
    var picker = unique(nodes.filter(function (n) {
        return n.ItemListBox &&
            n.ChooseBtn &&
            typeof n.ChooseBtn.label === 'string' &&
            CHOOSE_RE.test(n.ChooseBtn.label.trim()) &&
            !PAID_RE.test(n.ChooseBtn.label) &&
            visible(n.ChooseBtn);
    }));

    if (picker) {
        var crops = nodes.filter(function (n) { return n.name === 'cropItem'; });
        function coinAmount(n) {
            var todo = [n];
            var count = 0;
            while (todo.length && count++ < 100) {
                var x = todo.pop();
                if (x.name === 'cropItemName' && typeof x.text === 'string') {
                    var match = x.text.trim().match(COIN_AMOUNT_RE);
                    if (match) return Number(match[1].replace(/[.,]/g, ''));
                }
                var kids = x.$children || [];
                for (var i = 0; i < kids.length; i++) todo.push(kids[i]);
            }
            return 0;
        }
        var eligible = crops.filter(function (n) {
            return (n.currentState === 'normal' || n.currentState === 'chosen') &&
                coinAmount(n) > 0 &&
                n.enabled !== false &&
                n.SeedPriceBox && !visible(n.SeedPriceBox) &&
                n.RemindBtn && !visible(n.RemindBtn);
        });
        eligible.sort(function (a, b) { return coinAmount(b) - coinAmount(a); });
        var seed = eligible[0];
        if (!seed) return result('seed_unavailable');
        if (!state.selected) {
            var sel = fire(seed, 'select_highest_free_coin_seed');
            if (sel.status === 'action') state.selected = true;
            return sel;
        }
        // Selection must visibly change before Choose can be invoked. Never trust the earlier tap alone.
        if (seed.selected !== true && seed.currentState !== 'chosen') {
            return result('selection_unconfirmed');
        }
        if (!state.planted) {
            var pl = fire(picker.ChooseBtn, 'plant_highest_free_coin_seed');
            if (pl.status === 'action') state.planted = true;
            return pl;
        }
        return result('waiting_for_plant');
    }

    if (popOpen) return result('unknown_dialog');
    if (!main) return result('unknown_scene');

    if (visible(main.HarvestBtn) &&
        typeof main.HarvestBtn.label === 'string' &&
        HARVEST_RE.test(main.HarvestBtn.label.trim())) {
        if (state.harvest) return result('waiting_for_reward');
        var hr = fire(main.HarvestBtn, 'harvest');
        if (hr.status === 'action') state.harvest = true;
        return hr;
    }
    if (state.harvest) return result('harvest_result_unconfirmed');

    if (visible(main.PlantBtn) &&
        typeof main.PlantBtn.label === 'string' &&
        PLANT_RE.test(main.PlantBtn.label.trim())) {
        if (state.picker) return result('waiting_for_picker');
        var pr = fire(main.PlantBtn, 'open_seed_picker');
        if (pr.status === 'action') state.picker = true;
        return pr;
    }

    var kettle = unique(nodes.filter(function (n) { return n.name === 'kettle'; }));
    var control = unique(nodes.filter(function (n) { return n.KettleWaters && n.WaterNumber && visible(n); }));
    if (!kettle || !control || !main.WaterNumber || !visible(main.WaterNumber)) {
        return result('no_supported_control');
    }
    var available = Number(control.WaterNumber.text);
    var remaining = Number(main.WaterNumber.text);
    if (!Number.isFinite(available) || !Number.isFinite(remaining) || remaining < 0) {
        return result('unknown_water_state');
    }
    if (state.pending) {
        if (available >= state.pending.available && remaining >= state.pending.remaining) {
            if (Date.now() - state.pending.at > 5000) return result('watering_unconfirmed');
            return result('waiting_for_water');
        }
        state.pending = null;
    }
    if (state.water >= 3) {
        return result('watering_complete', { waterActions: state.water, remaining: remaining });
    }
    if (available <= 0) return result('no_water', { remaining: remaining });
    if (control.isWatering) return result('watering_busy');
    var wr = fire(control, 'water');
    if (wr.status === 'action') {
        state.water++;
        state.pending = { available: available, remaining: remaining, at: Date.now() };
    }
    return wr;
})(__FARM_OPTIONS__)
