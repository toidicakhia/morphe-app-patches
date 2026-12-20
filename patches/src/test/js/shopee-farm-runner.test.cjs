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
'use strict';

const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

const source = fs.readFileSync(
    path.join(__dirname, '../../main/resources/shopee/shopee-farm-runner.js'),
    'utf8'
);

let checks = 0;

function fixture() {
    const stage = { visible: true, $children: [] };
    stage.stage = stage;
    function node(props = {}, parent = stage) {
        const n = {
            visible: true,
            alpha: 1,
            stage,
            parent,
            $children: [],
            enabled: true,
            touchEnabled: true,
            width: 100,
            height: 40,
            localToGlobal: () => ({ x: 50, y: 20 }),
            ...props
        };
        parent.$children.push(n);
        return n;
    }
    const main = node();
    const pop = node({ name: 'popLayer' });
    main.HarvestBtn = node({ label: 'Harvest Now', visible: false }, main);
    main.PlantBtn = node({ label: 'Pick New Seed', visible: false }, main);
    main.WaterNumber = node({ text: '20' }, main);
    const kettle = node({ name: 'kettle' });
    const water = node({ KettleWaters: {}, WaterNumber: { text: '4' } });
    const events = [];
    const c = {
        location: { origin: 'https://games.shopee.vn', pathname: '/farm/' },
        document: { visibilityState: 'visible' },
        egret_stages: [stage],
        egret: {
            TouchEvent: {
                TOUCH_TAP: 'touchTap',
                dispatchTouchEvent: (n) => {
                    events.push(n);
                    return true;
                }
            }
        },
        options: { session: 'test', farm: true },
        Date,
        console
    };
    c.window = c;
    function run(options = {}) {
        c.options = { ...c.options, ...options };
        return JSON.parse(JSON.stringify(vm.runInNewContext(source.replace('__FARM_OPTIONS__', 'options'), c)));
    }
    return { c, node, main, pop, kettle, water, events, run };
}

function test(name, fn) {
    fn();
    checks++;
    console.log('PASS', name);
}

function seedPicker(f, label = 'Choose') {
    const p = f.node({ ItemListBox: {} }, f.pop);
    p.ChooseBtn = f.node({ label }, p);
    return p;
}

function seed(f, parent, text, state = 'normal', paid = false) {
    const s = f.node({ name: 'cropItem', currentState: state }, parent);
    const label = typeof text === 'number' ? `${text} Coins` : text;
    f.node({ name: 'cropItemName', text: label }, s);
    s.SeedPriceBox = f.node({ visible: paid }, s);
    s.RemindBtn = f.node({ visible: false }, s);
    return s;
}

// --- 18 ported upstream tests ---

test('wrong origin cannot dispatch', () => {
    const f = fixture();
    f.c.location.origin = 'https://other.example';
    assert.equal(f.run().status, 'wrong_origin');
    assert.equal(f.events.length, 0);
});

test('hidden document cannot dispatch', () => {
    const f = fixture();
    f.c.document.visibilityState = 'hidden';
    assert.equal(f.run().status, 'not_visible');
    assert.equal(f.events.length, 0);
});

test('omitted capability cannot dispatch', () => {
    const f = fixture();
    assert.equal(f.run({ farm: false }).status, 'disabled');
    assert.equal(f.events.length, 0);
});

test('unknown dialog blocks even a ready harvest', () => {
    const f = fixture();
    f.main.HarvestBtn.visible = true;
    f.node({}, f.pop);
    assert.equal(f.run().status, 'unknown_dialog');
    assert.equal(f.events.length, 0);
});

test('harvest dispatches once across repeated evaluations', () => {
    const f = fixture();
    f.main.HarvestBtn.visible = true;
    assert.equal(f.run().action, 'harvest');
    assert.equal(f.run().status, 'waiting_for_reward');
    assert.equal(f.events.length, 1);
});

test('hidden parent blocks its harvest', () => {
    const f = fixture();
    f.main.visible = false;
    f.main.HarvestBtn.visible = true;
    assert.notEqual(f.run().action, 'harvest');
});

test('dry run plans without dispatch', () => {
    const f = fixture();
    f.main.HarvestBtn.visible = true;
    assert.equal(f.run({ dryRun: true }).status, 'planned');
    assert.equal(f.events.length, 0);
});

test('reward confirmation ends before action', () => {
    const f = fixture();
    f.node({ text: '5 Coins' });
    f.node({ text: 'See My Coins' });
    assert.equal(f.run().status, 'reward_confirmation');
    assert.equal(f.events.length, 0);
});

test('watering waits for confirmed state change', () => {
    const f = fixture();
    assert.equal(f.run().action, 'water');
    assert.equal(f.run().status, 'waiting_for_water');
    assert.equal(f.events.length, 1);
    assert.equal(f.events[0], f.water);
});

test('watering cannot exceed three actions', () => {
    const f = fixture();
    for (let i = 0; i < 3; i++) {
        assert.equal(f.run().action, 'water');
        f.water.WaterNumber.text = String(3 - i);
        f.main.WaterNumber.text = String(19 - i);
    }
    assert.equal(f.run().status, 'watering_complete');
    assert.equal(f.events.length, 3);
});

test('empty water does not invoke a purchase prompt', () => {
    const f = fixture();
    f.water.WaterNumber.text = '0';
    assert.equal(f.run().status, 'no_water');
    assert.equal(f.events.length, 0);
});

test('ambiguous harvest scene is rejected', () => {
    const f = fixture();
    f.node({ HarvestBtn: f.main.HarvestBtn, PlantBtn: f.main.PlantBtn });
    assert.equal(f.run().status, 'unknown_scene');
    assert.equal(f.events.length, 0);
});

test('highest free available coin seed wins over low rewards, paid and sold-out seeds', () => {
    const f = fixture();
    const p = seedPicker(f);
    seed(f, p, 5);
    const best = seed(f, p, 100);
    seed(f, p, 1000, 'runout');
    seed(f, p, 500, 'normal', true);
    assert.equal(f.run().action, 'select_highest_free_coin_seed');
    assert.equal(f.events[0], best);
});

test('selection must visibly become chosen before planting', () => {
    const f = fixture();
    const p = seedPicker(f);
    const s = seed(f, p, 10);
    assert.equal(f.run().action, 'select_highest_free_coin_seed');
    assert.equal(f.run().status, 'selection_unconfirmed');
    assert.equal(f.events.length, 1);
    s.currentState = 'chosen';
    assert.equal(f.run().action, 'plant_highest_free_coin_seed');
    assert.equal(f.events[1], p.ChooseBtn);
});

test('sold-out and locked seeds cannot be selected', () => {
    const f = fixture();
    const p = seedPicker(f);
    seed(f, p, 100, 'runout');
    seed(f, p, 1000, 'lock');
    assert.equal(f.run().status, 'seed_unavailable');
    assert.equal(f.events.length, 0);
});

test('changing eligibility does not choose an unconfirmed replacement seed', () => {
    const f = fixture();
    const p = seedPicker(f);
    const first = seed(f, p, 100);
    seed(f, p, 10);
    f.run();
    first.currentState = 'runout';
    assert.equal(f.run().status, 'selection_unconfirmed');
    assert.equal(f.events.length, 1);
});

test('available 1 Coin OR item seed is selected when higher seeds are sold out', () => {
    const f = fixture();
    const p = seedPicker(f);
    const one = seed(f, p, '1 Coin OR 1 Shed Item');
    seed(f, p, 100, 'runout');
    assert.equal(f.run().action, 'select_highest_free_coin_seed');
    assert.equal(f.events[0], one);
    one.currentState = 'chosen';
    assert.equal(f.run().action, 'plant_highest_free_coin_seed');
});

test('higher available coin seed outranks mixed 1 coin option', () => {
    const f = fixture();
    const p = seedPicker(f);
    seed(f, p, '1 Coin OR 1 Shopee Candy Item');
    const best = seed(f, p, 10);
    assert.equal(f.run().action, 'select_highest_free_coin_seed');
    assert.equal(f.events[0], best);
});

// --- 8 VN-specific tests ---

test('wrong origin rejects com.shopee.my and spoofed vn subdomains', () => {
    for (const badOrigin of ['https://games.shopee.com.my', 'https://games.shopee.vn.evil.com']) {
        const f = fixture();
        f.c.location.origin = badOrigin;
        f.main.HarvestBtn.visible = true;
        assert.equal(f.run().status, 'wrong_origin', `expected wrong_origin for ${badOrigin}`);
        assert.equal(f.events.length, 0);
    }
});

test('pathname accepts /farm/ and /farm and rejects /farm/other', () => {
    for (const okPath of ['/farm/', '/farm']) {
        const f = fixture();
        f.c.location.pathname = okPath;
        f.main.HarvestBtn.visible = true;
        assert.equal(f.run().action, 'harvest', `expected harvest on ${okPath}`);
        assert.equal(f.events.length, 1);
    }
    const fBad = fixture();
    fBad.c.location.pathname = '/farm/other';
    fBad.main.HarvestBtn.visible = true;
    assert.equal(fBad.run().status, 'wrong_origin');
    assert.equal(fBad.events.length, 0);
});

test('unusual activity Vietnamese and English banners trigger needs_attention before any action', () => {
    for (const banner of ['Phát hiện hoạt động bất thường', 'Access restricted due to unusual activity']) {
        const f = fixture();
        f.main.HarvestBtn.visible = true;
        f.node({ text: banner });
        assert.equal(f.run().status, 'needs_attention', `expected needs_attention for "${banner}"`);
        assert.equal(f.events.length, 0);
    }
});

test('Vietnamese reward confirmation ends before action', () => {
    const cases = [
        { reward: '5 Xu', button: 'Xem Xu của tôi' },
        { reward: '100 Shopee Xu', button: 'Xem Shopee Xu' }
    ];
    for (const tc of cases) {
        const f = fixture();
        f.main.HarvestBtn.visible = true;
        f.node({ text: tc.reward });
        f.node({ text: tc.button });
        const r = f.run();
        assert.equal(r.status, 'reward_confirmation');
        assert.equal(r.reward, tc.reward);
        assert.equal(f.events.length, 0);
    }
});

test('Vietnamese harvest button dispatches harvest once', () => {
    for (const label of ['Thu hoạch ngay', 'Thu hoạch']) {
        const f = fixture();
        f.main.HarvestBtn.label = label;
        f.main.HarvestBtn.visible = true;
        assert.equal(f.run().action, 'harvest', `expected harvest for "${label}"`);
        assert.equal(f.run().status, 'waiting_for_reward');
        assert.equal(f.events.length, 1);
        assert.equal(f.events[0], f.main.HarvestBtn);
    }
});

test('Vietnamese plant button opens seed picker', () => {
    for (const label of ['Trồng cây mới!', 'Chọn hạt giống']) {
        const f = fixture();
        f.main.PlantBtn.label = label;
        f.main.PlantBtn.visible = true;
        assert.equal(f.run().action, 'open_seed_picker', `expected open_seed_picker for "${label}"`);
        assert.equal(f.run().status, 'waiting_for_picker');
        assert.equal(f.events.length, 1);
        assert.equal(f.events[0], f.main.PlantBtn);
    }
});

test('Vietnamese seed picker selects highest free Xu seed including thousand separators and mixed OR seeds', () => {
    const f = fixture();
    const p = seedPicker(f, 'Chọn');
    seed(f, p, '5 Xu');
    const best = seed(f, p, '1.000 Xu');
    seed(f, p, '1 Xu HOẶC 1 Vật phẩm');
    seed(f, p, '5.000 Xu', 'normal', true);
    seed(f, p, '10.000 Xu', 'runout');
    assert.equal(f.run().action, 'select_highest_free_coin_seed');
    assert.equal(f.events[0], best);
    best.currentState = 'chosen';
    assert.equal(f.run().action, 'plant_highest_free_coin_seed');
    assert.equal(f.events[1], p.ChooseBtn);
});

test('paid currency label on ChooseBtn is rejected', () => {
    for (const label of ['Mua 5.000₫', '5.000đ']) {
        const f = fixture();
        const p = seedPicker(f, label);
        seed(f, p, '100 Xu');
        assert.equal(f.run().status, 'unknown_dialog', `expected unknown_dialog for "${label}"`);
        assert.equal(f.events.length, 0);
    }
});

console.log(`${checks} state-transition and capability checks passed`);
