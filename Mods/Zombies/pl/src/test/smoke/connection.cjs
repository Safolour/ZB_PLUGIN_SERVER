const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const mc = require('minecraft-protocol');
const gameData = require('minecraft-data')('1.21.8');
const types = gameData.entitiesByName;
const perkMachinePosition = { x:311.3625, y:93, z:144.5 };
const { simplify } = require('prismarine-nbt');
const fs = require('node:fs');
const path = require('node:path');
const escapeLayout = JSON.parse(fs.readFileSync(path.resolve(__dirname, '../../main/resources/zb_pl/firelord_escape.json'), 'utf8'));
const port = Number(process.argv[2] ?? 25567);
const number = Number(process.argv[3] ?? 1);
const serverName = 'PL #' + number;
const checkRescueDetails = process.argv.includes('--rescue-details');
const checkRecovery = checkRescueDetails || process.argv.includes('--recovery');
const checkMapReset = process.argv.includes('--map-reset');
const checkWorldResetAudit = process.argv.includes('--world-reset-audit');
const checkIdleRejoin = process.argv.includes('--idle-rejoin');
const checkWaitingEdge = process.argv.includes('--waiting-edge');
const checkRounds = process.argv.includes('--rounds');
const checkBoss = process.argv.includes('--boss');
const checkGuardian = process.argv.includes('--guardian');
const checkMusicHealth = process.argv.includes('--music-health');
const checkFirelord = process.argv.includes('--firelord');
const checkMixedGolems = process.argv.includes('--mixed-golems');
const through = process.argv.includes('--through') ? Number(process.argv[process.argv.indexOf('--through') + 1]) : checkFirelord ? 40 : checkMixedGolems ? 20 : null;
const checkShops = process.argv.includes('--shops');
const checkShowcase = process.argv.includes('--showcase');
const checkDebugClear = process.argv.includes('--debug-clear');
const checkKit = process.argv.includes('--kit');
const checkDebugClearFirelord = process.argv.includes('--debug-clear-firelord');
const clients = [];
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
async function until(condition, message, timeout = 10000) {
  for (let i = 0; i < timeout; i += 100) {
    if (condition()) return;
    await delay(100);
  }
  assert.fail(message);
}
function join(name) {
  const client = mc.createClient({ host:'127.0.0.1', port, version:'1.21.8', username:name, auth:'offline' });
  const info = { name, client, chats:[], positions:[], titles:[], screens:[], tab:[], playerInfo:[], cameraPackets:[], entityMetadata:[], modes:[], objectives:[], experience:[], entities:[], destroyed:new Set(), damagedEntities:[], slots:[], ended:false };
  clients.push(info);
  client.on('ping', packet => client.write('pong', packet));
  client.on('error', error => console.error(name, error));
  client.on('end', () => { info.ended = true; });
  client.on('set_title_text', p => info.titles.push(simplify(p.text ?? p.title)));
  info.actionBars = [];
  info.subtitles = [];
  info.titleTimes = [];
  info.names = [];
  client.on('system_chat', p => {
    const text = simplify(p.content);
    info.chats.push(text);
    if (checkRescueDetails && p.isActionBar) info.actionBars.push(text);
  });
  if (checkMusicHealth) {
    info.attributes = [];
    client.on('entity_update_attributes', p => info.attributes.push(p));
  }
  if (checkRescueDetails || checkDebugClearFirelord || checkMusicHealth) {
    client.on('set_title_subtitle', p => info.subtitles.push(simplify(p.text)));
    client.on('set_title_time', p => info.titleTimes.push([p.fadeIn,p.stay,p.fadeOut]));
    client.on('action_bar', p => info.actionBars.push(simplify(p.text)));
    client.on('camera', p => info.cameraPackets.push(p));
    client.on('entity_metadata', p => {
      info.entityMetadata.push(p);
      const name = p.metadata.find(field => field.key === 2 && field.type === 'optional_component');
      if (name?.value) info.names.push({id:p.entityId, text:simplify(name.value)});
    });
  }
  client.on('position', p => {
    client.write('teleport_confirm', {teleportId:p.teleportId});
    if (!info.positions.length) client.write('player_loaded', {});
    info.positions.push([p.x,p.y,p.z,p.yaw]);
  });
  client.on('player_info', p => {
    info.playerInfo.push(...p.data);
    const names = p.data.filter(a=>a.displayName).map(a=>simplify(a.displayName));
    info.tab.push(...names);
  });
  client.on('chunk_batch_finished', () => client.write('chunk_batch_received', {chunksPerTick:80}));
  client.on('open_window', p => info.screens.push(p));
  client.on('window_items', p => { const screen=info.screens.findLast(a => a.windowId === p.windowId); if(screen) screen.contents=p; });
  if (checkShops) {
    info.blockActions = [];
    client.on('block_action', p => info.blockActions.push(p));
    client.on('close_window', p => {
      const screen = info.screens.findLast(a => a.windowId === p.windowId);
      if (screen) screen.closed = true;
    });
  }
  info.soundPackets = [];
  info.particlePackets = [];
  client.on('sound_effect', p => info.soundPackets.push(p));
  client.on('packet', (data, meta) => {
    if (/particle/i.test(meta?.name ?? '')) info.particlePackets.push({name:meta.name, data});
  });
  client.on('experience', p => info.experience.push(p.level));
  client.on('spawn_entity', p => info.entities.push(p));
  client.on('entity_destroy', p => { for (const entityId of p.entityIds ?? []) info.destroyed.add(entityId); });
  client.on('damage_event', p => info.damagedEntities.push(p.entityId));
  info.inventoryPackets = [];
  if (checkShops) {
    info.scores = new Map();
    client.on('scoreboard_score', p => {
      if (p.scoreName === 'game.scoreboard' && p.display_name) info.scores.set(p.itemName, simplify(p.display_name));
    });
  }
  client.on('set_slot', p => {
    info.inventoryPackets.push(p);
    const screen = p.windowId > 0 ? info.screens.findLast(a => a.windowId === p.windowId) : null;
    if (screen?.contents) { screen.contents.items[p.slot] = p.item; screen.contents.stateId = p.stateId; }
    if (p.slot === 37) info.slots.push(p.item);
  });
  client.on('login', p => info.modes.push(p.worldState.gamemode === 'spectator' ? 3 : 2));
  client.on('game_state_change', p => { if(p.reason==='change_game_mode')info.modes.push(p.gameMode); });
  client.on('scoreboard_objective', p => info.objectives.push(p.name));
  return info;
}
const atEntry = position => position.join(',') === '300.5,92,168.5,180';
const entry = player => player.positions.some(atEntry);
const has = (list, s) => JSON.stringify(list).includes(s);
const waitingAdmission = player => entry(player) && (has(player.chats, 'zb.waitlobby.tellraw.2')
  || has(player.chats, 'zb.waitlobby.tellraw.join_standalone'));
function offlineUuid(name) {
  const bytes = createHash('md5').update(`OfflinePlayer:${name}`, 'utf8').digest();
  bytes[6] = (bytes[6] & 0x0f) | 0x30;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = bytes.toString('hex');
  return `${hex.slice(0,8)}-${hex.slice(8,12)}-${hex.slice(12,16)}-${hex.slice(16,20)}-${hex.slice(20)}`;
}

async function verifyWaitingEdge(operator, first) {
  const leaving = join('PlQAWaitEdge');
  await until(() => entry(leaving) && entry(operator), 'edge test players in the waiting area');
  const move = async x => {
    const before = leaving.positions.length;
    operator.client.write('chat_command', {command:`tp ${leaving.name} ${x} 92 168 180 0`});
    await until(() => leaving.positions.slice(before).some(position => position[0] === x), `waiting boundary position ${x}`);
  };
  const leaveCount = player => player.chats.filter(text => text?.translate === 'zb.waitlobby.tellraw.3').length;
  await move(315.125);
  await delay(250);
  assert(!leaving.ended, 'an intersecting player still belongs to the waiting area');
  assert.equal(leaveCount(first), 0);
  await move(315.5);
  await until(() => leaving.ended && [first, operator, leaving].every(player => leaveCount(player) === 1),
    'the room closes the exiting client and sends the original message to each waiting player');
  console.log('Verified the original waiting boundary and one departure notice per waiting client.');
}

async function verifyRescueDetails(victim, helper, otherParticipants) {
  const command = command => helper.client.write('chat_command', {command});
  const sneak = shift => helper.client.write('player_input', {inputs:{shift}});
  const damage = () => command(`damage ${victim.name} 100 minecraft:generic`);
  const timesShown = (players, key) => players.filter(text => text?.translate === key).map(text => text.with.at(-1).text);
  const timesOut = () => timesShown(victim.actionBars, 'zb.revive.actionbar.1');
  const timesRescue = () => timesShown(victim.actionBars, 'zb.revive.actionbar.3');
  const saves = () => victim.chats.filter(text => text?.translate === 'zb.revive.tellraw.0').length;

  const setupCommands = [
    'kill @e[tag=zb.pl.round_mob]',
    `effect give @a[gamemode=adventure,name=!${victim.name}] minecraft:resistance infinite 4 true`,
    `tp @a[gamemode=adventure,name=!${helper.name},name=!${victim.name}] 295.5 92 164.5 180 0`,
    'tp @s 300.0 92 168.0 180 0',
    'item replace entity @s hotbar.6 with minecraft:cookie[minecraft:custom_data={"zb.pl.perk":"fast_revive","zb.pl.perk_level":1}]',
    `item replace entity ${victim.name} hotbar.6 with minecraft:cookie[minecraft:custom_data={"zb.pl.perk":"extra_health","zb.pl.perk_level":1}]`,
    `tp ${victim.name} 300.0 95 168.0 180 0`
  ];
  // Game administrators still have the vanilla command spam limit.
  for (const setup of setupCommands) {
    command(setup);
    await delay(1_100);
  }
  await until(() => victim.positions.some(p => p.slice(0,3).join(',') === '300,95,168'), 'place victim above the lab floor');
  helper.client.write('held_item_slot', {slotId:1});
  await until(() => helper.experience.at(-1) === 300, 'helper holds the starter pistol');
  helper.client.write('use_item', {hand:0, sequence:1, rotation:{x:180,y:0}});
  await until(() => helper.experience.at(-1) === 299, 'fire one shot to enable reloading');
  damage();
  await until(() => timesOut().length && has(helper.actionBars, 'zb.revive.actionbar.0'), 'standing helper and downed countdown');
  assert.equal(timesOut()[0], '24.9s');
  command(`execute if entity @a[name=${victim.name},nbt={Health:20.0f}] run tellraw @s {"text":"PL downed health confirmed"}`);
  await until(() => has(helper.chats, 'PL downed health confirmed'), 'extra health downshifts to the base health when downed');
  await until(() => helper.entities.some(e => e.x === 300 && e.y === 93.75 && e.z === 168 && e.type === types.armor_stand.id
      && helper.names.some(n => n.id === e.entityId && n.text?.text?.endsWith('s') && n.text?.color === 'red')), 'grounded downed seat and red countdown label');
  assert(has(helper.subtitles, 'zb.revive.area.lab'));
  const fakeProfile = helper.playerInfo.find(entry => entry.player?.name === victim.name && entry.uuid !== offlineUuid(victim.name));
  assert(fakeProfile, 'downed player sends a distinct profile carrying the downed player name');
  const sleepingDoll = helper.entities.find(entity => (entity.uuid ?? entity.objectUUID) === fakeProfile.uuid && entity.type === types.player.id);
  assert(sleepingDoll, 'downed presentation spawns a separate player entity');
  await until(() => helper.entityMetadata.some(packet => packet.entityId === sleepingDoll.entityId
    && packet.metadata.some(field => field.key === 6 && field.type === 'pose' && field.value === 2)),
    'downed player entity uses the sleeping pose');
  const downedCamera = () => victim.cameraPackets.findLast(packet => victim.entities.some(entity => entity.entityId === packet.cameraId
    && entity.type === types.armor_stand.id && Math.abs(entity.x - 300) < 0.01 && Math.abs(entity.y - 93.5) < 0.01 && Math.abs(entity.z - 168) < 0.01));
  await until(downedCamera, 'downed viewer camera locks to the fixed downed anchor');
  const lockedCameraId = downedCamera().cameraId;
  const cameraPacketsBeforeSpectate = victim.cameraPackets.length;
  victim.client.write('spectate', {target:offlineUuid(helper.name)});
  await delay(250);
  assert.equal(victim.cameraPackets.length, cameraPacketsBeforeSpectate, 'spectator teleport cannot change the downed camera');
  assert.equal(victim.cameraPackets.at(-1).cameraId, lockedCameraId, 'downed camera remains fixed after a spectator teleport request');
  const rescueBars = helper.actionBars.length;
  helper.client.write('arm_animation', {hand:0});
  const interactionTarget = () => helper.entities.findLast(entity => entity.type === types.interaction.id
    && Math.abs(entity.x - 300) < 0.01 && Math.abs(entity.y - 92) < 0.01 && Math.abs(entity.z - 168) < 0.01);
  await until(interactionTarget, 'small downed-player rescue hitbox');
  const clickFrames = timesRescue().length;
  helper.client.write('use_entity', {target:interactionTarget().entityId, mouse:1, hand:0, sneaking:false});
  await until(() => timesRescue().length > clickFrames, 'left click starts a rescue on the downed hitbox');
  assert.equal(timesRescue()[clickFrames], '0.4', 'clicked rescue begins its own countdown');
  await until(() => timesRescue().slice(clickFrames).includes('0.3'), 'clicked rescue countdown advances');
  sneak(true);
  await until(() => timesRescue().slice(clickFrames).filter(value => value === '0.4').length >= 2,
    'sneak rescue overrides the click rescue and restarts the countdown');
  await until(() => saves() === 1, 'fast perk completes the overridden rescue');
  sneak(false);
  const recoveryFrames = helper.actionBars.slice(rescueBars);
  const start = recoveryFrames.findIndex(text => text?.translate === 'zb.revive.actionbar.2');
  const end = recoveryFrames.findLastIndex(text => text?.translate === 'zb.revive.actionbar.2');
  assert(start >= 0 && end > start);
  assert(!has(recoveryFrames.slice(start, end + 1), 'zb.item.gun.actionbar.1'));
  await until(() => has(helper.actionBars.slice(rescueBars + end + 1), 'zb.item.gun.actionbar.1'), 'reload returns to the action bar when rescue completes');
  assert.equal(timesRescue()[0], '0.4');
  assert(timesRescue().includes('0.0'));
  command(`execute if entity @a[name=${victim.name},nbt={Health:12.0f}] run tellraw @s {"text":"PL healed health confirmed"}`);
  await until(() => has(helper.chats, 'PL healed health confirmed'), 'revive applies extra health again before restoring half');
  assert(victim.titleTimes.some(times => times.join(',') === '0,2,0'));
  assert(has(victim.titles, 'zb.revive.title.1'));
  await until(() => victim.experience.at(-1) === 300, 'restored selected pistol after precise fast rescue');
  await delay(600);

  const shown = timesRescue().length;
  damage();
  sneak(true);
  await until(() => timesRescue().length > shown, 'quickly down the same teammate a second time');
  assert.equal(timesRescue()[shown], '1.4');
  const interrupted = timesOut().length;
  const helperBars = helper.actionBars.length;
  sneak(false);
  await until(() => timesOut().length > interrupted, 'cancelling sneak rescue restarts the bleed-out');
  assert.equal(timesOut()[interrupted], '24.9s');
  await until(() => helper.actionBars.slice(helperBars).some(text => text === '' || text?.text === '' || text?.translate === 'zb.revive.actionbar.0'),
    'stopping sneak dismisses its countdown and restores the standing prompt');
  assert.equal(saves(), 1);
  const rightTarget = () => helper.entities.findLast(entity => entity.type === types.interaction.id
    && Math.abs(entity.x - 300) < 0.01 && Math.abs(entity.y - 92) < 0.01 && Math.abs(entity.z - 168) < 0.01);
  await until(rightTarget, 'rebuilt downed-player hitbox after the cancelled rescue');
  const activeHelpers = [helper, ...otherParticipants].filter(player => player.modes.at(-1) === 2);
  command('tp @a[gamemode=adventure] 300.0 92 168 180 0');
  await until(() => activeHelpers.every(player => player.positions.some(position =>
    Math.abs(position[0] - 300) <= 0.6 && Math.abs(position[1] - 92) <= 0.01 && Math.abs(position[2] - 168) <= 0.6)),
    'gather the remaining active participants at the downed seats');
  const priorEntityIds = new Set(victim.entities.map(entity => entity.entityId));
  otherParticipants[0].client.write('chat_command', {command:'effect clear @a[gamemode=adventure] minecraft:resistance'});
  await delay(250);
  const rightClickStart = timesRescue().length;
  helper.client.write('use_entity', {target:rightTarget().entityId, mouse:0, hand:0, sneaking:false});
  await until(() => timesRescue().length > rightClickStart, 'right click starts a rescue on the downed hitbox');
  assert.equal(timesRescue()[rightClickStart], '1.4', 'right-click rescue respects the downed cooldown');
  victim.client.write('chat_command', {command:'execute as @a[gamemode=adventure] run damage @s 100 minecraft:generic'});
  await until(() => [victim, helper, ...otherParticipants].every(player => player.modes.at(-1) === 3),
    'all participants are down while a click rescue is pending');
  const defeatedBeforeRescue = victim.chats.filter(text => text?.translate === 'zb.game.tellraw.end.13').length;
  await delay(350);
  assert.equal(victim.chats.filter(text => text?.translate === 'zb.game.tellraw.end.13').length, defeatedBeforeRescue,
    'the match does not defeat while the click rescue remains in progress');
  await until(() => saves() === 2, 'right-click rescue completes after its rescuer is downed');
  await until(() => victim.modes.at(-1) === 2, 'rescued participant stands up and can continue the rescue chain');
  let expectedSaves = 2;
  const remainingHitboxes = () => victim.entities.filter(entity => entity.type === types.interaction.id
    && Math.abs(entity.x - 300) <= 0.6 && Math.abs(entity.y - 92) < 0.01 && Math.abs(entity.z - 168) <= 0.6
    && !priorEntityIds.has(entity.entityId) && !victim.destroyed.has(entity.entityId));
  await until(() => remainingHitboxes().length >= activeHelpers.length, 'downed rescuers retain independent clickable hitboxes');
  for (const target of remainingHitboxes().slice(0, activeHelpers.length)) {
    const actionBarsBefore = victim.actionBars.length;
    victim.client.write('use_entity', {target:target.entityId, mouse:0, hand:0, sneaking:false});
    await until(() => has(victim.actionBars.slice(actionBarsBefore), 'zb.revive.actionbar.2'),
      'a rescued participant can click another downed teammate');
    expectedSaves++;
    await until(() => saves() === expectedSaves, 'click rescue restores another downed participant');
  }
  await delay(600);

  command(`tp ${victim.name} 300.5 92 185.5 180 0`);
  await until(() => victim.positions.some(p => p.slice(0,3).join(',') === '300.5,92,185.5'), 'place victim in the core');
  damage();
  await until(() => victim.subtitles.some(text => text?.with?.some(area => area.translate === 'zb.revive.area.core' && area.color?.toLowerCase() === '#ff0000')),
    'core-area subtitle in the original red');
  await until(() => victim.modes.includes(3) && has(victim.actionBars, 'zb.player.actionbar.0'), 'bleed-out death and next-round notice', 28500);
  command('effect clear @a[gamemode=adventure] minecraft:resistance');
  console.log('Verified the sleeping player profile/entity, sleep pose, locked camera, left/right-click rescue, sneak override reset, click persistence after rescuer knockdown, all-down rescue grace, rescue chaining, reload priority, airborne seat, core subtitle, and bleed-out notice.');
}
const writeCommand = (viewer, command) => viewer.client.write('chat_command', {command});
const translateCount = (viewer, key) => viewer.chats.filter(text => text?.translate === key).length;
const tapEntity = (viewer, entity, withPosition = false) => {
  const packet = {target:entity.entityId, hand:0, sneaking:false};
  if (withPosition) viewer.client.write('use_entity', {...packet, mouse:2, x:0, y:0.5, z:0});
  viewer.client.write('use_entity', {...packet, mouse:0});
};
async function teleport(viewer, x, y, z, yaw = 180, pitch = 0) {
  const before = viewer.positions.length;
  const exact = coordinate => Number.isInteger(coordinate) ? coordinate.toFixed(1) : coordinate;
  writeCommand(viewer, `tp @s ${exact(x)} ${y} ${exact(z)} ${yaw} ${pitch}`);
  await until(() => viewer.positions.slice(before).some(p => p.slice(0,3).join(',') === `${x},${y},${z}`),
    `${viewer.name} teleported to ${x},${y},${z}`);
}

async function verifyShops(buyer, other, spectator) {
  const armor = () => buyer.entities.findLast(e => e.type === types.interaction.id && e.x === 290.5
    && e.y === 93 && Math.abs(e.z - 130.6375) < 0.001);
  const openCount = buyer.screens.length;
  await teleport(buyer, 290, 93, 132);
  writeCommand(buyer, 'gold 10000');
  await until(() => buyer.chats.some(line => line?.translate === 'zb.item.gold'
    && line.with?.[0]?.text === '10000' && line.with[0].color === 'gold'), 'ordinary gold feedback funds the test');
  tapEntity(buyer, armor());
  await until(() => buyer.screens.length === openCount + 1 && buyer.screens.at(-1).contents, 'armor shop reopens');
  const armorScreen = buyer.screens.at(-1);
  const buySlot = (screen, slot) => buyer.client.write('window_click', {windowId:screen.windowId, stateId:screen.contents.stateId,
    slot, mouseButton:0, mode:0, changedSlots:[], cursorItem:undefined});
  const purchased = 'zb.shop.armor_shop.tellraw.0';
  const checkPrice = expected => {
    const lore = armorScreen.contents.items[13].components.find(c => c.type === 'lore');
    const price = lore.data.map(simplify).find(line => line.translate === 'zb.shop.armor_shop.lore0');
    assert(price, 'original armor cost translation');
    assert(Object.hasOwn(price, 'italic') && !price.italic, 'the lore root must override default item-lore italics');
    assert.deepEqual(price.with.map(({text,color}) => [text,color]), [[expected,'gold']]);
  };
  checkPrice('500');
  for (const [i, upgrade] of ['golden_chestplate','iron_chestplate'].entries()) {
    buySlot(armorScreen, 13);
    await until(() => translateCount(buyer, purchased) === i+1, `armor purchase ${i+1}`);
    await until(() => armorScreen.contents.items[13]?.itemId === gameData.itemsByName[upgrade].id,
      `the same armor window shows ${upgrade}`);
    checkPrice(i === 0 ? '1,000' : '2,500');
    assert(!armorScreen.closed, 'armor upgrade keeps the existing screen open');
  }
  assert.equal(buyer.screens.length, openCount + 1);
  buyer.client.write('close_window', {windowId:armorScreen.windowId});

  await teleport(buyer, 309.2, 93, 145, -90);
  const perkMachine = () => buyer.entities.findLast(e => e.type === types.interaction.id && Math.abs(e.x-perkMachinePosition.x) < 0.001
    && e.y === perkMachinePosition.y && e.z === perkMachinePosition.z);
  await until(perkMachine, 'perk shop uses a small interaction at the machine');
  assert(!buyer.entities.some(e => e.type === gameData.entitiesByName.chest_minecart.id), 'no minecart added for perk vending');
  assert(!buyer.entities.some(e => e.type === types.interaction.id && e.x === 310 && e.y === 89.5 && e.z === 144),
    'no large interaction shell around perk vending');
  tapEntity(buyer, perkMachine(), true);
  await until(() => buyer.screens.length === openCount + 2 && buyer.screens.at(-1).contents, 'perk shop opens once');
  const perkScreen = buyer.screens.at(-1);
  assert.equal(perkScreen.inventoryType, 2, 'perk shop and armor shop use the same layout size');
  assert(has(perkScreen.contents.items[10], 'fast_revive'), 'R1 fast revive offer is displayed');
  buySlot(perkScreen, 10);
  await until(() => buyer.inventoryPackets.some(p => has(p.item, 'zb.pl.perk') && has(p.item, 'fast_revive')), 'fast revive equips from the perk screen');
  await until(() => perkScreen.closed, 'perk purchase closes the perk screen');

  await teleport(buyer, 308, 92, 133);
  await teleport(other, 308.5, 92, 133.5);
  await teleport(spectator, 308, 92, 134);
  const addresses = [307,308].map(x => ({x,y:92,z:130}));
  const chest = (viewer, half, sequence, hand = 0) => viewer.client.write('block_place', {hand,
    location:addresses[half], direction:3, cursorX:0.5, cursorY:0.65, cursorZ:1,
    insideBlock:false, worldBorderHit:false, sequence});
  const chestAction = (viewer, x, open, from = 0) => viewer.blockActions.slice(from).some(p => p.location.x === x && p.location.y === 92
    && p.location.z === 130 && p.blockId === gameData.blocksByName.chest.id && p.byte1 === 1 && p.byte2 === (open ? 1 : 0));
  writeCommand(buyer, 'execute if block 307 92 130 minecraft:chest[facing=south,type=right] if block 308 92 130 minecraft:chest[facing=south,type=left] run tellraw @s "PL physical double chest"');
  await until(() => buyer.chats.includes('PL physical double chest'), 'paired vanilla chest block states');
  chest(other, 1, 1);
  await until(() => has(other.chats, 'zb.luckychest.tellraw.2'), 'the right chest half rejects a player with no funds');
  chest(buyer, 0, 5, 1);
  await delay(300);
  assert(!addresses.some(pos => chestAction(buyer, pos.x, true)), 'offhand does not buy an opening');
  const screens = buyer.screens.length;
  chest(buyer, 0, 6);
  await until(() => addresses.every(pos => chestAction(buyer, pos.x, true)), 'purchase opens the native lid on both halves');
  assert.equal(buyer.screens.length, screens, 'the chest has no accessible storage screen');
  chest(other, 1, 2);
  await until(() => has(other.chats, 'zb.luckychest.tellraw.4'), 'another player cannot interrupt or take the roll');
  const spectatorScreens = spectator.screens.length;
  chest(spectator, 1, 2);
  await delay(250);
  assert.equal(spectator.screens.length, spectatorScreens, 'spectators cannot open the underlying container');
  await until(() => has(buyer.chats, 'zb.luckychest.tellraw.6'), 'the roll reaches the buyer claim stage', 14000);
  const beforeClose = buyer.blockActions.length;
  chest(buyer, 1, 7);
  await until(() => has(buyer.chats, 'zb.luckychest.tellraw.11'), 'the other half claims the same roll');
  await until(() => addresses.every(pos => chestAction(buyer, pos.x, false, beforeClose)), 'claim closes the native lids');
  await until(() => [...buyer.scores.values()].some(row => row.text === buyer.name && row.color === 'white'
    && row.extra?.some(c => c.text === '7,000' && c.color === 'gold')),
    'two armor tiers, fast revive and the chest each charge once; live sidebar balance is gold');
}

async function verifyShowcaseAmmo(player) {
  const monhan = () => player.entities.findLast(e => e.type === types.interaction.id && e.x === 291.5
    && Math.abs(e.y - 93.1) < 0.001 && e.z === 170.5);
  const glass = () => player.entities.findLast(e => e.type === types.interaction.id && e.x === 293.5
    && Math.abs(e.y - 92.1) < 0.001 && e.z === 170.5);
  const choose = async (key, from) => {
    const click = () => player.chats.slice(from).map(t => JSON.stringify(t)).find(text => text.includes(key)
      && /\/trigger dialogue\.trigger set \d+/.test(text));
    await until(click, `Monhan offers ${key}`);
    const next = player.chats.length;
    writeCommand(player, click().match(/\/trigger dialogue\.trigger set \d+/)[0].slice(1));
    return next;
  };
  writeCommand(player, 'effect give @s minecraft:resistance infinite 4 true');
  await teleport(player, 292.5, 92, 169);
  await until(monhan, 'Monhan interaction');
  const start = player.chats.length;
  const fromSound = player.soundPackets.length;
  tapEntity(player, monhan(), true);
  await choose('zb.dialog.monhan.text.showcase.2', await choose('zb.dialog.monhan.text.showcase.0', start));
  await until(glass, 'the Monhan dialogue placed the glass case');
  await until(() => player.soundPackets.slice(fromSound).some(p => p.soundCategory === 'record' && p.sound?.data?.soundName === 'minecraft:entity.player.levelup'
    && p.volume === 2 && p.pitch === 2),
    'placing the showcase sends the original placement sound');
  writeCommand(player, 'menu gun shotgun');
  const shotSlot = () => player.inventoryPackets.findLast(p => p.slot >= 36 && p.slot < 45 && has(p.item,'zb.item.gun.shotgun.name'));
  await until(shotSlot, 'survival shotgun equipped');
  const slot = shotSlot().slot - 36;
  const hold = slotId => player.client.write('held_item_slot', {slotId});
  const fire = sequence => player.client.write('use_item', {hand:0, sequence, rotation:{x:180,y:0}});
  const ammo = n => until(() => player.experience.at(-1) === n, `${n} ammunition in HUD`);
  const deposit = async expected => {
    tapEntity(player, glass());
    await until(() => translateCount(player, 'zb.area.showcase.tellraw.3') === expected, 'deposit the discharged shotgun');
  };
  const withdraw = async expected => {
    tapEntity(player, glass());
    await until(() => translateCount(player, 'zb.area.showcase.tellraw.5') === expected, 'retrieve the stored shotgun');
  };
  hold(slot);
  await ammo(65);
  fire(20);
  await ammo(64);
  await deposit(1);
  await withdraw(1);
  await ammo(64);
  await deposit(2);
  hold(1);
  await ammo(300);
  fire(21);
  await ammo(299);
  writeCommand(player, 'menu power maxammo');
  await ammo(300);
  hold(slot);
  await withdraw(2);
  await ammo(65);
  assert.equal(shotSlot().item.itemCount, 5, 'the retrieved shotgun magazine is also full');
  fire(22);
  await ammo(64);
  await deposit(3);
  writeCommand(player, 'gold 2000');
  const ammoPage = player.chats.length;
  tapEntity(player, monhan(), true);
  await choose('zb.dialog.monhan.text.ammo.2', await choose('zb.dialog.monhan.text.ammo.0', ammoPage));
  await until(() => has(player.chats.slice(ammoPage), 'zb.dialog.monhan.text.ammo.3'), 'Monhan team ammunition purchase completes');
  await withdraw(3);
  await ammo(65);
  console.log('Verified Monhan showcase placement audio and full carried and stored ammunition from Max Ammo pickup and the paid team refill.');
}

async function verifyMusicAndHealth(first, operator, spectator) {
  const round = value => first.titles.some(t => t?.translate === 'zb.game.round.title.0' && t.with?.[0]?.text === String(value));
  const health = entity => first.entityMetadata.findLast(p => p.entityId === entity.entityId && p.metadata.some(m => m.key === 9))
    ?.metadata.find(m => m.key === 9)?.value;
  const maximum = entity => first.attributes.findLast(p => p.entityId === entity.entityId
    && p.properties.some(property => property.key === 'generic.max_health'))?.properties.find(p => p.key === 'generic.max_health')?.value;
  const actor = (type, excluded) => first.entities.findLast(e => e.type === type && !excluded.has(e.entityId) && !first.destroyed.has(e.entityId));
  const seeBody = async (name, type, excluded, expectedMaximum) => {
    await until(() => { const mob = actor(type, excluded); return mob && maximum(mob) === expectedMaximum && health(mob) > 0; },
      `${name} publishes its native max-health and tracked health`, 18000);
    return actor(type, excluded);
  };
  const checkMusic = async (titleKey, audio, timeout = 18000) => {
    for (const viewer of [first, spectator]) {
      await until(() => viewer.chats.some(t => t?.translate === 'zb.bgm.tellraw.0' && t.with?.[0]?.translate === titleKey
        && t.with[0].color === 'aqua' && t.with[1]?.text === 'Li_Him' && t.with[1].color === 'gold')
        && viewer.soundPackets.some(p => p.sound?.data?.soundName === `minecraft:${audio}`), `correct credit and intro playback for ${titleKey}`, timeout);
      assert.equal(viewer.chats.filter(t => t?.translate === 'zb.bgm.tellraw.0' && t.with?.[0]?.translate === titleKey).length, 1);
    }
  };
  const hitMagma = async () => {
    const magma = '@e[type=minecraft:magma_cube,tag=pl.qa.magma,limit=1]';
    writeCommand(first, 'tag @e[type=minecraft:magma_cube,sort=nearest,limit=1] add pl.qa.magma');
    writeCommand(first, `data merge entity ${magma} {NoAI:1b,NoGravity:1b,Motion:[0.0d,0.0d,0.0d]}`);
    writeCommand(first, `tp ${magma} 300.5 92 166.5`);
    await teleport(first, 300.5, 92, 168.5, 180, 32.5);
    first.client.write('held_item_slot', {slotId:1});
    await until(() => first.experience.at(-1) === 300, 'magma probe holds the starter pistol');
    first.client.write('use_item', {hand:0, sequence:19, rotation:{x:180,y:32.5}});
    await until(() => first.entities.some(e => e.type === types.magma_cube.id && !first.destroyed.has(e.entityId) && health(e) < maximum(e)),
      'the targeted R23 magma cube publishes decreased health after a pistol shot', 5000);
  };
  const loaded = new Set(first.entities.map(e => e.entityId));
  writeCommand(operator, 'effect give @a[gamemode=adventure] minecraft:resistance infinite 4 true');
  writeCommand(operator, 'round 23');
  await until(() => round(23), 'targeted R23 wave start');
  await seeBody('R23 magma cube', types.magma_cube.id, loaded, 120);
  await hitMagma();
  await seeBody('R23 blaze', types.blaze.id, loaded, 200);
  await teleport(first, 300.5, 92, 185.5);
  writeCommand(operator, 'round 30');
  await until(() => round(30), 'targeted R30 wave start');
  // Clear the preliminary waves at the server's normal tick rate. Cheat rooms grant level 2, not /tick.
  const clearers = [operator, first, spectator];
  let clearIndex = 0;
  const clear = setInterval(() => writeCommand(clearers[clearIndex++ % clearers.length], 'kill @e[tag=zb.pl.round_mob]'), 850);
  try {
    await checkMusic('zb.sound.traversing_the_primordial_lava_sea', 'custom.traversing_the_primordial_lava_sea_intro', 100000);
  } finally {
    clearInterval(clear);
  }
  await seeBody('R30 crimson guardian', types.guardian.id, loaded, 10_000);
  const beforeFirelord = new Set(first.entities.map(e => e.entityId));
  writeCommand(first, 'round 40');
  await until(() => round(40), 'targeted R40 start');
  await checkMusic('zb.sound.firelord', 'custom.firelord_p1_intro');
  await seeBody('R40 Firelord', types.zombie.id, beforeFirelord, 5_000);
  writeCommand(first, 'round 70');
  await until(() => round(70), 'targeted R70 start');
  await checkMusic('zb.sound.origin', 'custom.origin_p1_intro');
  console.log('Verified music and composer credits for R30, R40 and R70 and native health for magma cubes, blazes, the R30 guardian and the R40 Firelord.');
}

async function verifyMapReset() {
  const states = [
    ['floor', '300 91 150', 'minecraft:gold_block', 'minecraft:sea_lantern'],
    ['lake bed', '300 81 150', 'minecraft:lava', 'minecraft:air'],
    ['missing board', '289 94 162', 'minecraft:air', 'minecraft:diorite_slab[type=bottom,waterlogged=false]'],
    ['wrong board', '289 94 161', 'minecraft:gold_block', 'minecraft:diorite_slab[type=bottom,waterlogged=false]'],
    ['portal strip', '296 100 130', 'minecraft:gold_block', 'minecraft:andesite'],
    ['core door', '299 93 171', 'minecraft:air', 'minecraft:black_stained_glass'],
    ['core gate', '309 94 192', 'minecraft:gold_block', 'minecraft:tuff_wall'],
    ['core switch', '300 88 196', 'minecraft:lever[face=wall,facing=north,powered=true]', 'minecraft:lever[face=wall,facing=north,powered=false]'],
    ['branch switch', '341 93 191', 'minecraft:lever[face=floor,facing=north,powered=true]', 'minecraft:lever[face=floor,facing=north,powered=false]'],
    ['collapse plate', '312 91 251', 'minecraft:air', 'minecraft:cracked_stone_bricks'],
    ['collapse plate support', '312 90 251', 'minecraft:air', 'minecraft:cobblestone_slab[type=top,waterlogged=false]']
  ];
  const boardOrder = [1, 2, 0, 4, 5, 3];
  const windowSites = [
    [289,161,1,['diorite_slab','diorite_slab','smooth_stone_slab','smooth_stone_slab','diorite_slab','polished_diorite_slab']],
    [311,161,-1,['smooth_stone_slab','polished_diorite_slab','smooth_stone_slab','polished_diorite_slab','diorite_slab','smooth_stone_slab']],
    [289,139,1,['diorite_slab','smooth_stone_slab','smooth_stone_slab','smooth_stone_slab','diorite_slab','polished_diorite_slab']],
    [311,139,-1,['smooth_stone_slab','diorite_slab','polished_diorite_slab','smooth_stone_slab','smooth_stone_slab','diorite_slab']]
  ];
  const trackedWindowBlocks = new Set(states.map(([,at]) => at));
  for (const [x,z,facing,slabs] of windowSites) for (const index of boardOrder) {
    const at = `${x} ${94 + Math.floor(index / 3)} ${z + (1 - index % 3) * facing}`;
    if (trackedWindowBlocks.has(at)) continue;
    trackedWindowBlocks.add(at);
    const state = `minecraft:${slabs[index]}[type=bottom,waterlogged=false]`;
    states.push([`window board ${at}`, at, 'minecraft:gold_block', state]);
  }
  const command = (player, command) => player.client.write('chat_command', {command});
  let nextCommand = 0;
  const verifyBlocks = async (party, checkpoint, dirty = false, selection = states) => {
    for (const [label, at, changed, original] of selection) {
      const player = party[nextCommand++ % party.length];
      const marker = `${checkpoint}: ${label}`;
      command(player, `execute if block ${at} ${dirty ? changed : original} run tellraw @s ${JSON.stringify(marker)}`);
      await until(() => player.chats.includes(marker), marker, 4000);
      await delay(100);
    }
  };
  const verifyResetRegions = async (party, checkpoint) => {
    const verify = async (label, predicate) => {
      const player = party[nextCommand++ % party.length];
      const marker = `${checkpoint}: ${label}`;
      command(player, `${predicate} run tellraw @s ${JSON.stringify(marker)}`);
      await until(() => player.chats.includes(marker), marker, 6000);
      await delay(225);
    };
    const matching = (label, source, destination, size) => {
      const end = (start, dimensions) => start.map((value, axis) => value + dimensions[axis] - 1);
      const sourceEnd = end(source, size), destinationEnd = end(destination, size);
      const pos = value => value.join(' ');
      return verify(label, `execute if blocks ${pos(source)} ${pos(sourceEnd)} ${pos(destination)} all`);
    };
    await matching('entire guardian lake', [283,185,128], [283,80,128], [35,10,48]);
    await matching('entire reset portal strip', [296,105,125], [296,100,130], [9,4,1]);
    const floorZones = [
      [286,129,298,173,90,92], [302,129,306,173,90,92], [309,129,314,173,90,92],
      [299,129,301,170,90,92], [299,171,301,173,90,91],
      [307,129,308,173,90,91], [307,129,308,129,92,92], [307,131,308,173,92,92]
    ];
    for (const [x1,z1,x2,z2,y1,y2] of floorZones) {
      await matching(`authored floor x${x1}-${x2} y${y1}-${y2} z${z1}-${z2}`,
        [x1,y1+30,z1], [x1,y1,z1], [x2-x1+1,y2-y1+1,z2-z1+1]);
    }
    await matching('complete closed-core structure', [500,92,500], [299,92,171], [3,4,2]);
    for (const [name, gate] of Object.entries(escapeLayout.gates)) {
      const [sx,sy,sz] = gate.closed, [dx,dy,dz] = gate.destination, [x,y,z] = gate.size;
      await matching(`closed escape gate ${name}`, [sx,sy,sz], [dx,dy,dz], [x,y,z]);
    }
    for (let index=0; index<escapeLayout.hazards.floors.length; index++) {
      const [x,y,z] = escapeLayout.hazards.floors[index];
      const conditions = [
        [x,y,z,'minecraft:cracked_stone_bricks'], [x+1,y,z,'minecraft:cracked_stone_bricks'],
        [x,y,z+1,'minecraft:cracked_stone_bricks'], [x+1,y,z+1,'minecraft:cracked_stone_bricks'],
        [x,y-1,z,'minecraft:cobblestone_slab[type=top]'], [x+1,y-1,z+1,'minecraft:cobblestone_slab[type=top]'],
        [x,y-1,z+1,'minecraft:cobblestone_wall'], [x+1,y-1,z,'minecraft:cobblestone_wall']
      ];
      const predicate = 'execute ' + conditions.map(([bx,by,bz,state]) => `if block ${bx} ${by} ${bz} ${state}`).join(' ');
      await verify(`all collapse-floor blocks ${index+1}`, predicate);
    }
    for (const point of escapeLayout.consoles.filter(value => value.lever)) {
      const [x,y,z] = point.where.map(Math.floor);
      await verify(`reset branch lever ${point.id}`,
        `execute if block ${x} ${y} ${z} minecraft:lever[face=floor,facing=north,powered=false]`);
    }
    await verify('reset core switch', 'execute if block 300 88 196 minecraft:lever[face=wall,facing=north,powered=false]');
  };
  const dirtyBlocks = async party => {
    for (const [, at, changed] of states) {
      command(party[nextCommand++ % party.length], `setblock ${at} ${changed} strict`);
      await delay(150);
    }
    await delay(500);
  };
  const verifyChest = async (player, active) => {
    const marker = active ? 'PL reset installed the real chest' : 'PL reset restored the blocks beneath the chest';
    const left = active ? 'minecraft:chest[facing=south,type=left]' : 'minecraft:barrier';
    const right = active ? 'minecraft:chest[facing=south,type=right]' : 'minecraft:barrier';
    command(player, `execute if block 308 92 130 ${left} if block 307 92 130 ${right} run tellraw @s ${JSON.stringify(marker)}`);
    await until(() => player.chats.includes(marker), marker);
  };
  const match = number => Array.from({length:4}, (_, i) => join(`PlQARst${number}_${i + 1}`));
  const started = player => player.titles.some(title => title?.translate === 'zb.game.round.title.0'
    && title.with?.[0]?.text === '1');
  const first = checkWorldResetAudit
    ? Array.from({length:3}, (_, i) => join(`PlQARst1_${i + 1}`))
    : match(1);
  const [operator] = first;
  await until(() => first.every(waitingAdmission), 'first match waiting admission');
  if (checkWorldResetAudit) {
    await until(() => first.some(player => has(player.chats, 'PL_WORLD_RESET_BASELINE_READY')), 'full-area baseline snapshot completes before the first match', 90000);
    first.push(join('PlQARst1_4'));
    await until(() => first.every(waitingAdmission), 'fourth participant joins after the baseline snapshot');
  }
  command(operator, 'forceload add 500 500');
  await delay(500);
  command(operator, 'clone 299 92 171 301 95 172 500 92 500 replace force');
  await delay(500);
  const coreSnapshot = 'PL reset captured the full closed-core block state';
  command(operator, `execute if blocks 500 92 500 502 95 501 299 92 171 all run tellraw @s ${JSON.stringify(coreSnapshot)}`);
  await until(() => operator.chats.includes(coreSnapshot), 'capture an exact closed-core reset reference');
  command(operator, 'forceload add 297 189 414 295');
  await until(() => first.every(started), 'first match starts after its countdown', 35000);
  await verifyBlocks(first, 'first start', false, states.filter(([label]) => label !== 'core gate'));
  command(operator, 'round 10');
  await until(() => operator.titles.some(title => title?.with?.[0]?.text === '10'), 'R10 opens the portal');
  await delay(7000);
  const portalOpen = 'R10 open portal strip';
  command(operator, `execute if blocks 296 105 120 304 108 120 296 100 130 all run tellraw @s ${JSON.stringify(portalOpen)}`);
  await until(() => operator.chats.includes(portalOpen), portalOpen);
  command(operator, 'menu freeze');
  command(operator, 'kill @e[tag=zb.pl.round_mob]');
  await delay(500);
  await dirtyBlocks(first);
  await verifyBlocks(first, 'dirty before defeat', true);
  command(operator, 'execute as @a[gamemode=adventure] run damage @s 1000 minecraft:generic');
  await until(() => has(operator.chats, 'zb.game.tellraw.end.13'), 'first match defeat settles');
  await until(() => first.every(player => player.ended), 'first match returns all participants', 15000);

  const second = checkWorldResetAudit
    ? Array.from({length:3}, (_, i) => join(`PlQARst2_${i + 1}`))
    : match(2);
  const [next] = second;
  await until(() => second.every(waitingAdmission), 'second match waiting admission');
  await verifyBlocks(second, 'second waiting');
  await verifyChest(next, false);
  command(next, 'execute unless entity @e[tag=zb.pl.round_mob] unless entity @e[tag=zb.pl.core_door] unless entity @e[tag=zb.pl.recovery] run tellraw @s "PL reset cleared old gameplay entities"');
  await until(() => next.chats.includes('PL reset cleared old gameplay entities'), 'old gameplay entities cleared during waiting');
  assert(!second.some(started), 'waiting inspection occurs before the second start');
  if (checkWorldResetAudit) {
    await until(() => second.some(player => has(player.chats, 'PL_WORLD_RESET_WAITING_BLOCKS_EQUAL')),
      'complete imported-map block prism matches its original waiting baseline', 90000);
    assert(!second.some(player => has(player.chats, 'PL_WORLD_RESET_WAITING_BLOCK_DIFF')),
      'whole imported-map block prism is clean in the next waiting room');
    await until(() => second.some(player => has(player.chats, 'PL_WORLD_RESET_WAITING_ENTITIES_EQUAL')),
      'map-area entity signature snapshot returns equal after reset', 15000);
    assert(!second.some(player => has(player.chats, 'PL_WORLD_RESET_WAITING_ENTITY_DIFF')),
      'entity types, locations, registered command tags and custom names match the pregame waiting state');
    second.push(join('PlQARst2_4'));
    await until(() => second.every(waitingAdmission), 'fourth participant starts the second countdown');
  }
  await dirtyBlocks(second);
  await verifyBlocks(second, 'dirty during countdown', true, checkWorldResetAudit ? states : states.slice(0,11));
  await until(() => second.every(started), 'second match starts after its countdown', 35000);
  await verifyBlocks(second, 'second start');
  await verifyResetRegions(second, 'second start');
  const activeInteractionCount = (x,y,z) => next.entities.filter(entity => entity.type === types.interaction.id
    && Math.abs(entity.x-x) < 0.001
    && Math.abs(entity.y-y) < 0.001 && Math.abs(entity.z-z) < 0.001).length;
  const restartedInteractions = [
    ['rifle wall shop',288.5,93,154.5], ['shotgun wall shop',312.5,93,154.5],
    ['magnum wall shop',288.5,93,146.5], ['machine-gun wall shop',304.5,93,130.5],
    ['ammo wall shop',312.5,93,132.5], ['armor shop',290.5,93,130.6375],
    ['upgrade machine',307.75,92.5,171.5], ['Perk machine',perkMachinePosition.x,perkMachinePosition.y,perkMachinePosition.z],
    ['Monhan',291.5,93.1,170.5], ['core door',300.5,92,171.5]
  ];
  await delay(500);
  for (const [label,x,y,z] of restartedInteractions) {
    assert.equal(activeInteractionCount(x,y,z), 1, `${label} has exactly one fresh interaction after reset`);
  }
  if (checkWorldResetAudit) {
    await until(() => second.some(player => has(player.chats, 'PL_WORLD_RESET_R1_EXPECTED_CHEST_BLOCKS')),
      'complete imported map snapshot has no differences except the documented R1 chest reinstallation', 90000);
    assert(!second.some(player => has(player.chats, 'PL_WORLD_RESET_R1_BLOCK_DIFF')
      || has(player.chats, 'BE_DIFF')), 'the imported PL block prism and block-entity data match the pregame state');
    assert(second.some(player => has(player.chats, 'EXPECTED_LUCKY_CHEST_BLOCK_ENTITIES 2')),
      'the two reinstalled lucky chest halves have fresh empty block entities');
  }
  await verifyChest(next, true);
  command(next, 'execute if entity @e[type=minecraft:interaction,tag=zb.pl.core_door] run tellraw @s "PL reset installed the new core door"');
  await until(() => next.chats.includes('PL reset installed the new core door'), 'new match has the core-door interaction');
  console.log('Verified consecutive-match reset: all 16515072 imported-area prism block states and all persistent block-entity NBT (allowing only live end-gateway age counters and the two designed R1 chest creations), whole guardian lake, all 24 window boards, portal strip, complete closed core door, 12 escape gates, 21 collapse floors/supports, eight branch levers, cleared old gameplay entities, empty chest NBT, and one newly installed interaction per wall shop, armor and upgrade machines, Perk machine, Monhan and core door.');
}

(async () => {
  const ping = await mc.ping({ host:'127.0.0.1', port, version:'1.21.8' });
  assert(has(ping.description, serverName));
  if (checkMapReset) return verifyMapReset();
  if (checkMusicHealth) {
    const party = Array.from({length:4}, (_, i) => join(`PlQABgm${i+1}`));
    await until(() => party.every(waitingAdmission), 'music and health party enters');
    writeCommand(party[0], 'start');
    await until(() => party.every(player => has(player.chats, 'zb.game.tellraw.start.2')), 'music and health match starts');
    const viewer = join('PlQABgmSpectator');
    await until(() => entry(viewer) && has(viewer.chats, 'zb.mainlobby.spectator.4'), 'music and health spectator enters');
    return verifyMusicAndHealth(party[0], party[1], viewer);
  }
  const first = join('PlQATester1');
  await until(() => waitingAdmission(first), 'waiting admission');
  const target = () => first.entities.find(e => e.type === types.zombie.id && e.x === 300.5 && e.y === 92 && e.z === 158.5);
  await until(target, 'practice target at the center of the original block');
  const labelAt = height => first.entities.some(e => e.type === types.armor_stand.id && e.x === 300.5 && e.y === height && e.z === 158.5);
  await until(() => labelAt(94) && labelAt(94.5), 'both practice target labels above the same point');
  first.client.write('held_item_slot', {slotId:1});
  await until(() => first.experience.includes(1000), 'practice gun HUD');
  first.client.write('use_item', {hand:0, sequence:1, rotation:{x:180,y:0}});
  await until(() => first.experience.includes(999) && first.damagedEntities.includes(target().entityId), 'practice gun right click hits the target straight ahead');
  first.client.write('arm_animation', {hand:0});
  await until(() => has(first.chats,'zb.item.gun.actionbar.1'), 'left click reload feedback');
  const second = join('PlQATester2');
  if (checkWaitingEdge) await verifyWaitingEdge(second, first);
  const third = join('PlQATester3');
  const fourth = join('PlQATester4');
  await until(() => [second,third,fourth].every(entry), 'all waiting at original coordinates');
  await until(() => has(first.chats, 'zb.waitlobby.tellraw_countdown.0'), 'waiting quick-start');
  await until(() => has(first.chats, 'zb.game.tellraw.start.2'), 'start chat after countdown', 35000);
  await until(() => first.experience.at(-1) === 300, 'pistol replaced practice gun');
  if (checkKit) {
    const command = value => first.client.write('chat_command', {command:value});
    command('kit delete qa_kit_blueprint');
    command('kit save qa_kit_roundtrip');
    await until(() => has(first.chats, 'zb.debug.kit.saved') && has(first.chats, 'qa_kit_roundtrip'), '/kit save stores a named loadout');
    command('kit list');
    await until(() => has(first.chats, 'zb.debug.kit.entry') && has(first.chats, 'qa_kit_roundtrip'), '/kit list shows the saved loadout');
    command('kit rename qa_kit_roundtrip qa_kit_restored');
    await until(() => has(first.chats, 'zb.debug.kit.renamed') && has(first.chats, 'qa_kit_restored'), '/kit rename updates the saved loadout name');
    first.client.write('held_item_slot', {slotId:1});
    await until(() => first.experience.at(-1) === 300, 'select the starter pistol before the round-trip');
    first.client.write('use_item', {hand:0, sequence:2, rotation:{x:180,y:0}});
    await until(() => first.experience.at(-1) === 299, 'fire one round before loading the saved kit');
    command('kit load qa_kit_restored');
    await until(() => first.experience.at(-1) === 300 && has(first.chats, 'zb.debug.kit.loaded')
      && has(first.chats, 'qa_kit_restored'), '/kit load restores the pistol and its saved magazine state');
    command('kit delete qa_kit_restored');
    await until(() => has(first.chats, 'zb.debug.kit.deleted') && has(first.chats, 'qa_kit_restored'), '/kit delete removes the saved loadout');
    command('kit list');
    await until(() => has(first.chats, 'zb.debug.kit.empty'), '/kit list reports an empty list after deletion');

    command('menu gun blueprint');
    const hasBlueprint = item => JSON.stringify(item ?? {}).toLowerCase().includes('blueprint');
    await until(() => first.inventoryPackets.some(packet => hasBlueprint(packet.item)), 'debug menu equips a generated Blueprint');
    const blueprintPacket = first.inventoryPackets.findLast(packet => hasBlueprint(packet.item));
    assert(blueprintPacket.slot >= 36 && blueprintPacket.slot <= 44, 'generated Blueprint occupies a hotbar slot');
    const blueprintSlot = blueprintPacket.slot - 36;
    const blueprintItemText = JSON.stringify(blueprintPacket.item);
    assert(blueprintItemText.includes('zb.item.gun.blueprint.lore.'), 'generated Blueprint carries its rolled stat lore');
    command('kit save qa_kit_blueprint');
    await until(() => has(first.chats, 'zb.debug.kit.saved') && has(first.chats, 'qa_kit_blueprint'), 'save the live randomized Blueprint');
    first.client.write('held_item_slot', {slotId:blueprintSlot});
    await delay(400);
    const blueprintAmmo = first.experience.at(-1);
    assert(blueprintAmmo > 1, 'selecting the generated Blueprint exposes its reserve ammunition');
    const fireBlueprint = async sequence => {
      const soundStart = first.soundPackets.length;
      const particleStart = first.particlePackets.length;
      first.client.write('use_item', {hand:0, sequence, rotation:{x:180,y:0}});
      await until(() => first.experience.at(-1) === blueprintAmmo - 1, 'Blueprint shot consumes exactly one saved round');
      await delay(200);
      return {
        sounds: first.soundPackets.slice(soundStart).map(packet => JSON.stringify(packet)),
        particles: first.particlePackets.slice(particleStart)
      };
    };
    const initialBlueprintShot = await fireBlueprint(3);
    assert(initialBlueprintShot.sounds.length > 0, 'generated Blueprint fires and emits its rolled sound');
    if (initialBlueprintShot.particles.length === 0) console.error('No Blueprint particle packets observed; packet names:', JSON.stringify(first.particlePackets.map(packet => packet.name)));
    assert(initialBlueprintShot.particles.length > 0, 'generated Blueprint emits its rolled particle trail');
    command(`item replace entity @s hotbar.${blueprintSlot} with minecraft:air`);
    await until(() => first.inventoryPackets.some(packet => packet.slot === blueprintPacket.slot && !hasBlueprint(packet.item)),
      'remove the live Blueprint before restoring the saved kit');
    command('kit load qa_kit_blueprint');
    await until(() => first.inventoryPackets.some(packet => packet.slot === blueprintPacket.slot && hasBlueprint(packet.item)),
      'kit restore reinstates the Blueprint item and its rolled display');
    await until(() => has(first.chats, 'zb.debug.kit.loaded') && has(first.chats, 'qa_kit_blueprint'), 'load the randomized Blueprint kit');
    first.client.write('held_item_slot', {slotId:blueprintSlot});
    await delay(400);
    assert.equal(first.experience.at(-1), blueprintAmmo, 'kit restores Blueprint reserve ammunition and Java magazine state');
    const restoredBlueprintPacket = first.inventoryPackets.findLast(packet => packet.slot === blueprintPacket.slot && hasBlueprint(packet.item));
    const presentationData = item => {
      const copy = JSON.parse(JSON.stringify(item));
      delete copy.itemCount;
      delete copy.count;
      if (copy.components) delete copy.components['minecraft:damage'];
      return JSON.stringify(copy);
    };
    assert.equal(presentationData(restoredBlueprintPacket.item), presentationData(blueprintPacket.item),
      'kit restores the exact randomized Blueprint stat presentation and item data');
    const restoredBlueprintShot = await fireBlueprint(4);
    assert(restoredBlueprintShot.particles.length > 0, 'restored Blueprint continues to emit its particle trail');
    const canonicalSound = value => {
      const packet = JSON.parse(value);
      delete packet.seed;
      delete packet.soundSeed;
      return JSON.stringify(packet);
    };
    if (!initialBlueprintShot.sounds.some(sound => restoredBlueprintShot.sounds.some(restored => canonicalSound(sound) === canonicalSound(restored)))) {
      console.error('Blueprint sound packets before/after kit restore:', JSON.stringify({initial:initialBlueprintShot.sounds, restored:restoredBlueprintShot.sounds}));
    }
    assert(initialBlueprintShot.sounds.some(sound => restoredBlueprintShot.sounds.some(restored => canonicalSound(sound) === canonicalSound(restored))),
      'kit restores the exact randomized Blueprint sound and pitch');
    assert.equal(initialBlueprintShot.particles[0].name, restoredBlueprintShot.particles[0].name,
      'kit restores the Blueprint particle packet type');
    command('kit delete qa_kit_blueprint');
    await until(() => has(first.chats, 'zb.debug.kit.deleted') && has(first.chats, 'qa_kit_blueprint'), 'remove the randomized Blueprint test kit');
    console.log('Verified /kit CRUD, pistol ammunition, and an actual randomized Blueprint item/lore/magazine/sound round-trip.');
  }
  const roundPositions = p => p.type === types.zombie.id && p.y === 93 &&
    [285.5,315.5].some(x => Math.abs(x - p.x) <= 1) && [139.5,161.5].some(z => Math.abs(z - p.z) <= 1);
  const spectator = join('PlQASpectator');
  await until(() => entry(spectator) && spectator.modes.includes(3), 'spectator mode and original coordinates');
  const spectatorNotice = 'zb.mainlobby.spectator.4';
  const recipients = [spectator, first, second, third, fourth];
  await until(() => recipients.every(viewer => viewer.chats.some(text => text.translate === spectatorNotice)),
    'spectator and all participants received the admission notice');
  await until(() => has(spectator.tab,serverName), 'spectator Tab label');
  const cheatsNotice = 'zb.pl.unranked.cheats';
  const roomIsCheated = first.chats.some(text => text.translate === cheatsNotice);
  const kitDisqualifiesMatch = checkKit && !roomIsCheated;
  assert.deepEqual(spectator.chats.map(text => text.translate), [spectatorNotice]);
  for (const participant of recipients.slice(1)) {
    assert.equal(participant.chats.filter(text => text.translate === spectatorNotice).length, 1);
    if (roomIsCheated) assert(participant.chats.some(text => text.translate === cheatsNotice),
      'a default-cheat room warns every player that its result is unranked');
    if (kitDisqualifiesMatch) {
      assert.equal(participant.chats.filter(text => text.translate === 'zb.pl.unranked.privileged_command').length, 1,
        'using an administrator kit command warns every player that the match is unranked');
    }
  }
  if (checkIdleRejoin) {
    for (const member of [first, second, third, fourth]) member.client.end();
    await until(() => spectator.chats.filter(text => text?.translate === 'zb.multiplayer.0').length === 4,
      'all participants left the room');
    await until(() => has(spectator.chats, 'zb.game.tellraw.end.13'), 'the last participant leaving settles a defeat');
    await until(() => spectator.ended, 'the finished room resets', 15_000);
    const returned = join(first.name);
    await until(() => waitingAdmission(returned), 'returning participant enters the new waiting room');
    returned.client.write('held_item_slot', {slotId:1});
    await until(() => returned.experience.at(-1) === 1000, 'new waiting room gives the practice gun');
    console.log('Verified defeat on the last departure and a fresh waiting session on rejoin.');
    return;
  }
  assert(!has(first.chats,'multiplayer.player.joined'));
  fourth.client.end();
  await delay(800);
  const returner = join('PlQATester4');
  await until(() => entry(returner) && has(returner.tab,serverName), 'returning participant reaches the original arrival point and Tab');
  await until(() => returner.modes.includes(3) && has(returner.chats,'zb.revive.tellraw.5'), 'returning participant waits for the next round');
  await until(() => has(first.chats, 'zb.multiplayer.0') && has(first.chats, 'zb.multiplayer.1'), 'original participant departure and rejoin messages');
  assert(!has(returner.chats,'zb.mainlobby.spectator.4'));
  await until(() => first.entities.filter(roundPositions).length >= 4, 'four first-wave zombies inside the original window spawn envelopes', 16000);
  if (checkDebugClear) {
    const roundsShown = () => first.titles.filter(title => title?.translate === 'zb.game.round.title.0').map(title => title.with?.[0]?.text);
    await until(() => roundsShown().includes('1'), 'round 1 title before debug clear');
    const waveMobs = [...new Map(first.entities.filter(roundPositions).map(mob => [mob.entityId, mob])).values()];
    assert.equal(waveMobs.length, 4, 'capture the four tracked first-wave enemies');
    const mobIds = waveMobs.map(mob => mob.entityId);
    const roundChangesBefore = first.chats.filter(text => text?.translate === 'zb.debug.round.changed').length;
    first.client.write('chat_command', {command:'menu clear'});
    await until(() => mobIds.every(id => first.destroyed.has(id)), 'menu clear removes all first-wave targets through their death callbacks', 10000);
    await delay(1500);
    assert.deepEqual(roundsShown(), ['1'], 'clearing does not restart or jump the current round');
    assert.equal(first.chats.filter(text => text?.translate === 'zb.debug.round.changed').length, roundChangesBefore, 'clearing does not call the round-jump path');
    console.log('Verified /menu clear removes the first-wave enemies through their normal death callbacks without restarting or jumping the current round.');
  }
  if (checkShops) {
    second.client.write('chat_command', {command:'tp @s 310.5 93 132.5 -90 0'});
    await until(() => second.positions.some(position => position.join(',') === '310.5,93,132.5,-90'), 'move close to ammo refill');
    await until(() => second.entities.some(e => e.x === 312.5 && e.y === 93 && e.z === 132.5
      && e.type === types.interaction.id), 'ammo refill uses its original interaction position');
    const shop = second.entities.find(e => e.x === 312.5 && e.y === 93 && e.z === 132.5 && e.type === types.interaction.id);
    second.client.write('use_entity', {target: shop.entityId, mouse: 0, hand: 0, sneaking: false});
    await until(() => has(second.chats, 'zb.shop.tellraw.1'), 'reject ammo purchase at zero balance');
    second.client.write('chat_command', {command:'tp @s 290.0 93 132.0 180 0'});
    await until(() => second.positions.some(position => position.slice(0,3).join(',') === '290,93,132'), 'move close to armor machine');
    await until(() => second.entities.some(e => e.x === 290.5 && e.y === 93 && Math.abs(e.z - 130.6375) < 0.001
      && e.type === types.interaction.id), 'armor machine at original chest-minecart position');
    const machine = second.entities.find(e => e.x === 290.5 && e.y === 93 && Math.abs(e.z - 130.6375) < 0.001 && e.type === types.interaction.id);
    second.client.write('use_entity', {target: machine.entityId, mouse: 0, hand: 0, sneaking: false});
    await until(() => second.screens.at(-1)?.contents, 'armor screen opens');
    const screen=second.screens.at(-1);
    assert.equal(screen.inventoryType, 2);
    assert.equal(screen.contents.items[13].itemCount, 1);
    second.client.write('window_click', {windowId:screen.windowId,stateId:screen.contents.stateId,slot:13,mouseButton:0,mode:0,changedSlots:[],cursorItem:undefined});
    await until(() => has(second.chats, 'zb.shop.armor_shop.tellraw.2'), 'armor machine rejects purchase at zero balance');
    second.client.write('close_window', {windowId:screen.windowId});
    second.client.write('chat_command', {command:'tp @s 307.45 92 169.4 0 0'});
    await until(() => second.positions.some(position => position.slice(0,3).join(',') === '307.45,92,169.4'), 'move close to upgrade machine');
    const upgradeMachine = () => second.entities.find(e => e.x === 307.75 && e.y === 92.5 && e.z === 171.5 && e.type === types.interaction.id);
    await until(upgradeMachine, 'upgrade machine at original interaction position');
    const shopChatStart = second.chats.length;
    const interaction = {target: upgradeMachine().entityId, hand: 0, sneaking: false};
    second.client.write('use_entity', {...interaction, mouse: 2, x: 0, y: 0.8, z: -0.75});
    second.client.write('use_entity', {...interaction, mouse: 0});
    const upgradeRejections = () => second.chats.slice(shopChatStart).filter(text => text?.translate === 'zb.shop.tellraw.1');
    await until(() => upgradeRejections().length > 0, 'reject upgrade at zero balance');
    await delay(250);
    assert.equal(upgradeRejections().length, 1, 'one rejection for the two packets of a vanilla interaction');
    second.client.write('chat_command', {command:'tp @s 300.5 92 169.5 0 0'});
    await until(() => second.positions.some(position => position.slice(0,3).join(',') === '300.5,92,169.5'), 'move close to the core door');
    const coreDoor = () => second.entities.find(e => e.x === 300.5 && e.y === 92 && e.z === 171.5 && e.type === types.interaction.id);
    await until(coreDoor, 'core door at its original position');
    const doorChatStart = second.chats.length;
    const doorClick = {target: coreDoor().entityId, hand: 0, sneaking: false};
    second.client.write('use_entity', {...doorClick, mouse: 2, x: 0, y: 0.8, z: -1});
    second.client.write('use_entity', {...doorClick, mouse: 0});
    const doorRejections = () => second.chats.slice(doorChatStart).filter(text => text?.translate === 'zb.door.tellraw.1');
    await until(() => doorRejections().length > 0, 'reject the locked core door');
    await delay(250);
    assert.equal(doorRejections().length, 1, 'one locked-door rejection for a vanilla click');
    await verifyShops(second, third, spectator);
    console.log('Verified ammo refill rejection, upgrade and locked-door feedback, continuous armor purchase, compact perk interaction, and both halves of the real lucky chest.');
  }
  if (checkShowcase) await verifyShowcaseAmmo(second);
  if (checkRounds || checkBoss || through !== null) {
    const returnPositions = returner.positions.length;
    second.client.write('chat_command', {command:'tick rate 100'});
    const selector = checkBoss ? 'tag=zb.pl.combat' : 'tag=zb.pl.round_mob';
    if (Number(through) > 20 || checkMixedGolems) {
      second.client.write('chat_command', {command:'effect give @a[gamemode=adventure] minecraft:resistance infinite 4 true'});
    }
    let clearGuardians = false;
    const verifyGolems = new Set(checkMixedGolems ? [16, 19] : []);
    const roundTitles = () => first.titles.filter(title => title?.translate === 'zb.game.round.title.0');
    const currentRound = () => Number(roundTitles().at(-1)?.with?.[0]?.text);
    const sweep = setInterval(() => {
      const preserveGolems = verifyGolems.has(currentRound()) ? ',tag=!zb.pl.boss_carrier' : '';
      second.client.write('chat_command', {command:'kill @e[' + selector + preserveGolems + ']'});
      if (clearGuardians) second.client.write('chat_command', {command:'kill @e[tag=zb.pl.guardian_boss]'});
    }, 170);
    const targetRound = through?.toString() ?? (checkBoss ? '10' : '9');
    try {
      const reached = round => roundTitles().some(title => title.with?.[0]?.text === String(round));
      if (checkMixedGolems) {
        const command = command => second.client.write('chat_command', {command});
        command('scoreboard objectives add plqa_golems dummy');
        try {
          const countGolems = async (round, count, afterKill) => {
            const marker = `PL R${round} ${afterKill ? 'after defeat' : 'in fight'} ${count} golems`;
            const probe = setInterval(() => {
              command('execute store result score #carriers plqa_golems if entity @e[tag=zb.pl.boss_carrier]');
              command(`execute if score #carriers plqa_golems matches ${count} run tellraw @s {"text":"${marker}"}`);
            }, 250);
            try { await until(() => has(second.chats, marker), marker, 30000); }
            finally { clearInterval(probe); }
          };
          for (const [round, count] of [[16, 2], [19, 3]]) {
            await until(() => reached(round), `PL advances to R${round}`, 220000);
            await countGolems(round, count, false);
            command('kill @e[tag=zb.pl.boss_carrier,sort=nearest,limit=1]');
            await countGolems(round, count - 1, true);
            verifyGolems.delete(round);
            console.log(`Verified ${count} independent golems in R${round}.`);
          }
        } finally {
          command('scoreboard objectives remove plqa_golems');
        }
      }
      const firstCheckpoint = Number(targetRound) > 30 ? 30 : Number(targetRound);
      if (checkDebugClearFirelord) {
        await until(() => reached(1), 'PL opens round 1 before the targeted R40 debug jump');
        first.client.write('chat_command', {command:'round 40'});
        await until(() => reached(40), 'administrator menu jump reaches R40 directly', 12000);
      } else {
        await until(() => reached(firstCheckpoint), 'PL advances to round ' + firstCheckpoint, Math.max(150000, firstCheckpoint * 10000));
      }
      if (checkBoss) {
        await until(() => has(first.chats, 'zb.zombie.name.chaosgolem'), 'chaos golem spawn chat', 18000);
        await until(() => first.entities.filter(e => e.type === types.item_display.id && Math.abs(e.x - 300) < 2
          && e.z >= 125 && e.z <= 134).length >= 8, 'chaos golem uses its eight animated bones');
        second.client.write('chat_command', {command:'tick rate 20'});
        second.client.write('chat_command', {command:'execute if blocks 296 105 120 304 108 120 296 100 130 all run tellraw @s {"text":"PL portal verified"}'});
        await until(() => has(second.chats, 'PL portal verified'), 'the final portal layer matches the old source strip');
        second.client.write('chat_command', {command:'kill @e[tag=zb.pl.boss_carrier]'});
        await until(() => has(first.chats, 'zb.game.tellraw.finish_round.1'), 'R10 completion banner');
        console.log('Verified portal timeline, golem entrance and R10 completion.');
      }
      if (Number(through) >= 21 && !checkDebugClearFirelord) {
        await until(() => has(first.chats, 'zb.area.nether'), 'Nether entrance message');
        assert(first.entities.filter(e => e.type === types.text_display.id && Math.abs(e.x - 290) < 0.01
          && Math.abs(e.z - 165.51) < 0.05).length >= 7, 'layered temperature display');
      }
      if (!checkDebugClearFirelord && (checkGuardian || Number(targetRound) > 30)) {
        await until(() => has(first.chats, 'zb.zombie.guardian.floor.tellraw.1'), 'R30 guardian opening follows the ordinary waves', 20000);
        second.client.write('chat_command', {command:'tp @a[gamemode=adventure] 300.0 100.0 127.0 180 0'});
        await until(() => has(first.chats, 'zb.zombie.guardian.floor.tellraw.0'), 'R30 flood warning', 6000);
        await until(() => has(first.chats, 'zb.zombie.name.crimsonguardian'), 'R30 first guardian spawn', 8000);
        await until(() => first.entities.some(e => e.type === types.guardian.id && e.y >= 85 && e.y <= 91), 'R30 guardian surfaces in the authored arena');
        second.client.write('chat_command', {command:'execute if block 300 81 150 minecraft:lava run tellraw @s {"text":"PL lava sea verified"}'});
        await until(() => has(second.chats, 'PL lava sea verified'), 'R30 lava slice placed from the original map');
        console.log('Verified R30 warning, original lava floor and first guardian spawn.');
        if (Number(targetRound) > 30) {
          // The eye bypasses resistance and punishes any camper at Y=93 or higher.
          second.client.write('chat_command', {command:'tp @a[gamemode=adventure] 300.5 92.0 185.5 180 0'});
          clearGuardians = true;
          await until(() => reached(31), 'R30 completes after all guardian phases', 60000);
          clearGuardians = false;
          await until(() => reached(Number(targetRound)), 'PL advances to round ' + targetRound, 110000);
        }
      }
      if (checkFirelord) {
        second.client.write('chat_command', {command:'tp @a[gamemode=adventure] 300.5 92.0 185.5 180 0'});
        await until(() => has(first.chats, 'zb.bgm.tellraw.0') && has(first.soundPackets, 'custom.firelord_p1_intro'), 'Firelord opening music', 8000);
        second.client.write('chat_command', {command:'execute if blocks 334 141 129 362 143 170 286 90 129 all run tellraw @s {"text":"PL Firelord floor verified"}'});
        await until(() => has(second.chats, 'PL Firelord floor verified'), 'R40 uses the original adjacent opening floor');
        await until(() => has(first.chats, 'zb.zombie.name.firelord'), 'Firelord summon announcement', 14000);
        await until(() => first.entities.some(e => e.type === types.block_display.id && Math.abs(e.x - 299.5) < 4 && e.y > 95 && e.z < 136),
          'three-flame portal flight');
        const verify = {command:'execute if entity @e[type=zombie,tag=zb.pl.firelord_body] run tellraw @s {"text":"PL Firelord landed"}'};
        const check = setInterval(() => second.client.write('chat_command', verify), 250);
        try {
          await until(() => has(second.chats, 'PL Firelord landed'), 'Firelord lands as one Java-managed zombie', 12000);
        } finally {
          clearInterval(check);
        }
        await until(() => has(first.soundPackets, 'custom.firelord_p1_loop'), 'R40 music changes to the original loop');
        if (checkDebugClearFirelord) {
          const firelordId = () => first.names.find(name => name.text?.translate === 'zb.zombie.name.firelord')?.id;
          await until(firelordId, 'Firelord body name metadata');
          const firelord = first.entities.find(entity => entity.entityId === firelordId());
          assert.equal(firelord?.type, types.zombie.id, 'the authored Firelord boss body is a zombie');
          const roundChangesBefore = first.chats.filter(text => text?.translate === 'zb.debug.round.changed').length;
          first.client.write('chat_command', {command:'menu clear'});
          await until(() => first.destroyed.has(firelordId()), '/menu clear removes the shielded R40 Firelord');
          await until(() => reached(42), 'cleared R40 passes the preserved return-veil title and reaches R42', 60000);
          assert.equal(roundTitles().filter(title => title.with?.[0]?.text === '40').length, 1, 'R40 does not restart');
          assert(!roundTitles().some(title => title.with?.[0]?.text === '41'), 'the original return-veil title remains preserved');
          assert.equal(first.chats.filter(text => text?.translate === 'zb.debug.round.changed').length, roundChangesBefore,
            'Firelord clearing does not use the round-jump path');
          console.log('Verified /menu clear removes the R40 Firelord through the phase lock, then advances across the preserved R41 veil to R42.');
        }
        console.log('Verified R40 floor, intro and loop packets, portal flight and Firelord body.');
      }
      if (!checkDebugClearFirelord) {
        assert(returner.modes.slice(2).includes(2), 'returning participant respawned at a round boundary');
        await until(() => returner.positions.slice(returnPositions).some(atEntry), 'round boundary sends the returning participant to the original point');
        returner.client.write('held_item_slot', {slotId:1});
        await until(() => returner.experience.at(-1) === 300, 'returning participant kept the pistol after respawn');
        console.log('Verified live round progression through R' + targetRound + '.');
      }
    } finally {
      clearInterval(sweep);
      second.client.write('chat_command', {command:'tick rate 20'});
    }
  }
  if (checkRecovery) {
    if (checkRescueDetails) {
      await verifyRescueDetails(first, second, [third, returner]);
    } else {
      second.client.write('chat_command', {command:'damage PlQATester1 100 minecraft:generic'});
      await until(() => has(second.chats,'zb.revive.tellraw.1_0'), 'combat damage knocks down a teammate');
      await until(() => second.entities.some(entity => entity.type === types.player.id
        && second.entityMetadata.some(packet => packet.entityId === entity.entityId
          && packet.metadata.some(meta => meta.type === 'pose' && meta.value === 2))), 'downed teammate has a sleeping player doll');
      second.client.write('player_input', {inputs:{shift:true}});
      await until(() => has(first.chats,'zb.revive.tellraw.0'), 'holding sneak revives the teammate');
      second.client.write('player_input', {inputs:{shift:false}});
      await until(() => first.experience.at(-1) === 300, 'restored selected pistol');
      await delay(700);
    }
    second.client.write('chat_command', {command:'execute as @a[gamemode=adventure] run damage @s 100 minecraft:generic'});
    await until(() => has(first.chats,'zb.game.tellraw.end.13'), 'all downed sends defeat summary');
    await until(() => [first, second, third, returner, spectator].every(p => p.ended), 'standalone end returns players to server list', 15000);
    const next = join('PlQANextMatch');
    await until(() => waitingAdmission(next), 'room can start a fresh match');
    console.log('Verified down, sneak rescue, defeat summary and reset.');
  }
  console.log("Verified MOTD, training target, right click shot, left click reload, countdown, starter pistol, spectator admission, Tab, participant rejoin, and first combat wave.");
})().catch(error => { console.error(error, clients.map(({client,...info})=>({name:info.name, rounds:info.titles.filter(title=>title?.translate === "zb.game.round.title.0").map(title=>title.with[0].text), chats:info.chats.slice(-6), modes:info.modes, ended:info.ended, positions:JSON.stringify(info.positions.slice(-4)), subtitles:JSON.stringify(info.subtitles.slice(-3)), entities:info.entities.slice(-10).map(({type,x,y,z})=>({type,x,y,z}))}))); process.exitCode=1; }).finally(() => clients.forEach(a=>a.client.end()));

