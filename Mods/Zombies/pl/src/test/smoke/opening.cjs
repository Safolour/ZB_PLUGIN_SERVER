'use strict';
// Four unprivileged clients use normal movement, shooting, reloading and shop interactions.
const assert = require('node:assert/strict');
const mc = require('minecraft-protocol');
const data = require('minecraft-data')('1.21.8');
const entities = data.entitiesByName;
const { simplify } = require('prismarine-nbt');
const waves = require('../../main/resources/zb_pl/waves.json');
const port = Number(process.argv[2]);
const targetRound = Number(process.argv[3] ?? 4);
assert(Number.isInteger(port) && port > 0 && port <= 65535, 'Usage: node opening.cjs <local test port> [target round 2–6 or 10]');
assert(Number.isInteger(targetRound) && (targetRound >= 2 && targetRound <= 6 || targetRound === 10), 'Use an opening round from 2 to 6, or 10 for the shop and portal run');
const names = ['PlInputA', 'PlInputB', 'PlInputC', 'PlInputD'];
const mobTypes = new Set([entities.zombie.id, entities.husk.id, entities.zombie_villager.id]);
const clients = [];
const wait = ms => new Promise(resolve => setTimeout(resolve, ms));
const radians = 180 / Math.PI;
const withShops = targetRound === 10;
const duration = withShops ? 625_000 : targetRound > 4 ? 285_000 : 210_000;
const sounds = [];
let buyer;
let pistolRefills = 0;
let reachedPortal;
const shopVisits = [
    { id: 'rifle', at: [288.5, 93, 154.5], path: [[300, 154.5], [290.4, 154.5]], text: 'zb.shop.tellraw.6', price: 500 },
    { id: 'ammo', at: [312.5, 93, 132.5], path: [[301.5, 168], [301.5, 132.5], [310.6, 132.5]], text: 'zb.shop.tellraw.4', price: 500 },
];
let sinceRound = Date.now();
let round = 0;
const roundSpawns = new Map();

function position(current, packet) {
    const flags = packet.flags ?? {};
    return {
        x: packet.x + (flags.x ? current.x : 0),
        y: packet.y + (flags.y ? current.y : 0),
        z: packet.z + (flags.z ? current.z : 0),
    };
}

function join(name, index) {
    const net = mc.createClient({ host: '127.0.0.1', port, version: '1.21.8', username: name, auth: 'offline' });
    const state = {
        name, net, at: null, mobs: new Map(), playing: false, mode: 2, health: 20, down: false,
        balance: 0, shops: new Map(), sequence: 0, aimed: 0, reloadInputs: 0, reserve: 0, shotInputs: 0, shotsSeen: 0,
    };
    clients.push(state);
    net.on('error', error => { state.error = error.message; });
    net.on('end', () => { state.ended = true; });
    net.on('ping', packet => net.write('pong', packet));
    net.on('position', packet => {
        state.at = position(state.at ?? { x: 0, y: 0, z: 0 }, packet);
        if (state.trip) ++state.trip.corrections;
        net.write('teleport_confirm', { teleportId: packet.teleportId });
        net.write('player_loaded', {});
    });
    net.on('chunk_batch_finished', () => net.write('chunk_batch_received', { chunksPerTick: 80 }));
    net.on('update_health', packet => { state.health = packet.health; });
    net.on('game_state_change', packet => {
        if (packet.reason === 'change_game_mode') state.mode = packet.gameMode;
    });
    net.on('login', packet => { state.entityId = packet.entityId; });
    net.on('system_chat', packet => {
        const text = simplify(packet.content);
        if (text?.translate === 'zb.game.tellraw.start.2') {
            state.playing = true;
            net.write('held_item_slot', { slotId: 1 });
        }
        if (state.trip && text?.translate === state.trip.shop.text) {
            state.trip.response = text;
        }
        if (text?.translate === 'zb.shop.tellraw.1' && state.trip) {
            state.trip.noFunds = true;
        }
        if (text?.translate === 'zb.revive.tellraw.3' || text?.translate === 'zb.revive.tellraw.3_0') state.down = true;
    });
    net.on('experience', packet => {
        if (!state.playing || packet.level > 300) return;
        if (state.reserve > packet.level) ++state.shotsSeen;
        if (packet.level === 300 && state.trip?.shop.id === 'ammo' && state.trip.clicks > 0) state.pistolRefilled = true;
        state.reserve = packet.level;
    });
    net.on('set_title_text', packet => {
        const text = simplify(packet.text);
        if (text?.translate !== 'zb.game.round.title.0') return;
        state.down = false;
        if (index !== 0) return;
        round = Number(text.with?.[0]?.text);
        sinceRound = Date.now();
        if (round === targetRound) reachedPortal = Date.now();
        console.log('PL_INPUT_ROUND ' + round);
    });
    net.on('scoreboard_score', packet => {
        if (packet.scoreName !== 'game.scoreboard' || !packet.display_name) return;
        const line = simplify(packet.display_name);
        const value = line?.extra?.find(part => part.translate === 'zb.game.scoreboard.player.0');
        const number = value?.with?.[0]?.text;
        if (line?.text === name && typeof number === 'string' && /^[\d,]+$/.test(number)) state.balance = Number(number.replaceAll(',', ''));
    });
    net.on('sound_effect', packet => {
        if (index !== 0 || packet.soundCategory !== 'ambient') return;
        const key = packet.sound?.data?.soundName?.replace(/^minecraft:/, '') ?? data.sounds[packet.sound?.soundId + 1]?.name;
        if (key !== 'entity.elder_guardian.curse') return;
        sounds.push({ round, key, category: packet.soundCategory, position: [packet.x / 8, packet.y / 8, packet.z / 8],
            volume: packet.volume, pitch: packet.pitch });
    });
    net.on('spawn_entity', packet => {
        if (packet.type === entities.interaction.id) {
            const offer = shopVisits.find(shop => shop.at.every((pos, i) => pos === [packet.x, packet.y, packet.z][i]));
            if (offer) state.shops.set(offer.id, packet.entityId);
        }
        if (!state.playing || !mobTypes.has(packet.type)) return;
        state.mobs.set(packet.entityId, { x: packet.x, y: packet.y, z: packet.z, type: packet.type, baby: false });
        if (index === 0 && round > 0) roundSpawns.set(round, (roundSpawns.get(round) ?? 0) + 1);
    });
    net.on('entity_metadata', packet => {
        const mob = state.mobs.get(packet.entityId);
        if (!mob) return;
        const baby = packet.metadata.find(field => field.key === entities.zombie.metadataKeys.indexOf('baby'));
        if (baby) mob.baby = baby.value;
    });
    net.on('entity_status', packet => {
        if (packet.entityStatus === 3) state.mobs.delete(packet.entityId);
    });
    net.on('entity_destroy', packet => {
        for (const entityId of packet.entityIds) state.mobs.delete(entityId);
    });
    function relative(packet) {
        const mob = state.mobs.get(packet.entityId);
        if (!mob) return;
        mob.x += packet.dX / 4096;
        mob.y += packet.dY / 4096;
        mob.z += packet.dZ / 4096;
    }
    net.on('rel_entity_move', relative);
    net.on('entity_move_look', relative);
    function absolute(packet) {
        const existing = state.mobs.get(packet.entityId);
        if (existing) Object.assign(existing, position(existing, packet));
    }
    net.on('entity_teleport', absolute);
    net.on('sync_entity_position', absolute);
    return state;
}

function play(member, number, pulse) {
    if (!member.at || !member.playing || member.mode !== 2 || member.trip) return;
    if (withShops && member.usingRifle && member.reserve === 0) {
        member.net.write('held_item_slot', { slotId: 1 });
        member.usingRifle = false;
        member.reserve = 300;
        return;
    }
    const candidates = [];
    for (const [id, mob] of member.mobs) {
        const dx = mob.x - member.at.x;
        const dz = mob.z - member.at.z;
        const reach = Math.hypot(dx, dz);
        if (reach < 0.05 || reach > 37) continue;
        if (withShops && (mob.x < 288.85 || mob.x > 312.15)) continue;
        candidates.push({ id, reach, dx, dz, mob });
    }
    candidates.sort((a, b) => a.reach - b.reach || a.id - b.id);
    const target = candidates[Math.min(pulse % 17 >= 13 ? (number + pulse) % 3 : 0, candidates.length - 1)];
    if (!target) return;
    ++member.aimed;
    if (member.down) return;
    if (member.aimed % 48 === 0) {
        member.net.write('arm_animation', { hand: 0 });
        ++member.reloadInputs;
        return;
    }
    const yaw = Math.atan2(-target.dx, target.dz) * radians;
    const scale = target.mob.type === entities.zombie_villager.id ? 0.8 : 1;
    const height = scale * (target.mob.baby ? 0.5 : 1);
    const verticalOffset = height * (pulse % 4 < 3 ? 1.65 : 0.94);
    const pitch = -Math.atan2(target.mob.y + verticalOffset - (member.at.y + 1.62), target.reach) * radians;
    member.net.write('look', { yaw, pitch, flags: { onGround: true } });
    member.net.write('use_item', { hand: 0, sequence: ++member.sequence, rotation: { x: yaw, y: pitch } });
    ++member.shotInputs;
}

function startTrip(player, shop) {
    player.trip = { shop, atStart: [player.at.x, player.at.z], steps: [...shop.path], direction: 'there', corrections: 0, clicks: 0 };
    console.log('PL_INPUT_VISIT ' + JSON.stringify({ player: player.name, shop: shop.id, round, balance: player.balance }));
}

function advanceTrip(player) {
    const trip = player.trip;
    if (!trip) return;
    assert(!player.ended && !player.down && player.mode === 2, `${player.name} must stay active on the shop trip`);
    assert(trip.corrections <= 8, `${player.name} repeatedly collided at ${JSON.stringify(player.at)}`);
    const waypoint = trip.steps[0];
    if (waypoint) {
        const dx = waypoint[0] - player.at.x, dz = waypoint[1] - player.at.z;
        const distance = Math.hypot(dx,dz);
        if (distance <= 0.025) { trip.steps.shift(); return; }
        const fraction = Math.min(distance, 0.19) / distance;
        const next = { x: player.at.x + dx * fraction, y: 92, z: player.at.z + dz * fraction };
        player.net.write('position_look', { ...next, yaw: Math.atan2(-dx,dz) * radians, pitch: 0, flags: { onGround: true } });
        player.at = next;
        return;
    }
    if (trip.direction === 'back') {
        delete player.trip;
        return;
    }
    if (trip.response) {
        if (trip.shop.id === 'ammo' && !player.pistolRefilled) return;
        const value = trip.response.with?.[0]?.translate;
        assert.equal(value, trip.shop.id === 'rifle' ? 'zb.shop.tellraw.rifle' : 'zb.shop.tellraw.pistol', 'original delivered gun caption');
        if (trip.shop.id === 'rifle') {
            player.net.write('held_item_slot', { slotId: 2 });
            player.rifle = true;
            player.usingRifle = true;
            player.reserve = 288;
        } else {
            ++pistolRefills;
            player.pistolRefilled = false;
        }
        console.log('PL_INPUT_PURCHASE ' + JSON.stringify({ player: player.name, shop: trip.shop.id, at: player.at, value, round,
            ...(trip.shop.id === 'ammo' ? { ammo: player.reserve } : {}), corrections: trip.corrections }));
        trip.direction = 'back';
        trip.steps = [...trip.shop.path.slice(0, -1).reverse(), trip.atStart];
        return;
    }
    if (trip.noFunds || trip.clicks >= 7) assert.fail(`${trip.shop.id} did not accept ${player.name}, balance ${player.balance}, at ${JSON.stringify(player.at)}`);
    if (Date.now() - (trip.lastClick ?? 0) < 450) return;
    assert(player.shops.has(trip.shop.id), `missing ${trip.shop.id} interaction`);
    const dx = trip.shop.at[0] - player.at.x, dz = trip.shop.at[2] - player.at.z;
    const yaw = Math.atan2(-dx, dz) * radians;
    const pitch = -Math.atan2(trip.shop.at[1] + 0.35 - (player.at.y + 1.62), Math.hypot(dx, dz)) * radians;
    player.net.write('look', { yaw, pitch, flags: { onGround: true } });
    player.net.write('use_entity', { target: player.shops.get(trip.shop.id), mouse: 0, hand: 0, sneaking: false });
    ++trip.clicks;
    trip.lastClick = Date.now();
}

(async () => {
    const start = Date.now();
    for (const [index, name] of names.entries()) {
        join(name, index);
        await wait(230);
    }
    let pulse = 0;
    let lastReport = Date.now();
    while ((round < targetRound || withShops && Date.now() - reachedPortal < 9250) && Date.now() < start + duration) {
        if (withShops && round >= 3 && !buyer) {
            buyer = clients.find(member => member.playing && !member.down && member.balance >= shopVisits[0].price && member.shops.has('rifle'));
            if (buyer) startTrip(buyer, shopVisits[0]);
        }
        if (withShops && round >= 5 && round < targetRound && buyer?.rifle && clients.every(member => !member.trip)) {
            const eligible = clients.filter(member => !member.usingRifle && member.playing && !member.down
                && member.balance >= shopVisits[1].price && member.reserve < 160 && member.shops.has('ammo'));
            eligible.sort((a, b) => a.reserve - b.reserve);
            if (eligible.length > 0) startTrip(eligible[0], shopVisits[1]);
        }
        for (const [number, member] of clients.entries()) {
            assert(!member.ended && !member.error, [member.name, member.error].join(' '));
            if (member.trip) advanceTrip(member);
            else if (!withShops || pulse % 4 === 0) play(member, number, withShops ? pulse / 4 : pulse);
        }
        ++pulse;
        if (Date.now() - lastReport > 15_000) {
            lastReport = Date.now();
            console.log(JSON.stringify({ round, secondsInRound: Math.round((Date.now() - sinceRound) / 1000),
                remaining: Array.from(clients[0].mobs.values()), spawns: Object.fromEntries(roundSpawns), players: clients.map(({ name, at, health, down, balance, reserve, shotsSeen, shotInputs }) => ({ name, at, health, down, balance, reserve, shotsSeen, shotInputs })) }));
        }
        await wait(withShops ? 53 : 205);
    }
    assert.equal(round, targetRound, `normal-speed fight stopped at round ${round}`);
    for (let r = 1; r < targetRound; ++r) {
        const expected = waves.find(entry => entry.round === r).wave
            .flatMap(wave => wave.mob).reduce((sum, mob) => sum + mob.count, 0);
        assert.equal(roundSpawns.get(r), expected, `R${r} mob count`);
    }
    assert(clients.every(member => member.playing && member.shotInputs > 0 && member.shotsSeen > 0 && member.health > 0));
    if (withShops) {
        assert(buyer?.rifle && pistolRefills > 0, 'buy rifle and refill pistol to 300 through the wall interactions');
        console.log('PL_INPUT_PORTAL ' + JSON.stringify(sounds));
        assert.equal(sounds.length, 15, 'original portal activation sound sequence');
        for (const sound of sounds) {
            assert.deepEqual(sound.position, [300.5, 99, 131.5]);
            assert.equal(sound.volume, 10);
            assert(Math.abs(sound.pitch - 1.4) < 0.00001);
        }
    }
    console.log('PL_INPUT_PASSED ' + JSON.stringify({ round, spawns: Object.fromEntries(roundSpawns), players: clients.map(({ name, health, shotInputs, reloadInputs, shotsSeen, reserve }) => ({ name, health, shotInputs, reloadInputs, shotsSeen, reserve })) }));
})().catch(error => { console.error(error); process.exitCode = 1; }).finally(() => {
    for (const member of clients) member.net.end();
});
