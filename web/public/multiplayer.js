/**
 * Impact Valley — Serverless WebRTC P2P Multiplayer (Star topology via PeerJS Cloud).
 * Zero backend required; works directly on GitHub Pages HTTPS.
 */
(function () {
  var MAX_PEERS = 8; // Total remote slots supported by Simulation.remotePlayers
  var ROOM_PREFIX = 'ivm-mp-';
  var CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  var ICE_SERVERS = [
    { urls: 'stun:stun.l.google.com:19302' },
    { urls: 'stun:stun1.l.google.com:19302' },
    { urls: 'stun:stun.cloudflare.com:3478' }
  ];

  var callbacks = null;
  var peer = null;
  var isHost = false;
  var connected = false;
  var roomCode = '';
  var localId = '';
  var localName = loadSavedName();
  var localSlot = 0;
  var suppressTraffic = true;
  var currentMapId = 0; // 0 = Impact Valley, 1 = Nürburgring GP

  // Host tracks guest connections: Map<peerId, { conn, fastConn, id, name, slot, lastStateSeq }>
  var guests = new Map();
  // Temporary holder if a guest's fast binary channel arrives before its control channel
  var pendingFastConns = new Map();
  // Guest tracks control (reliable JSON) + fast (unordered binary) connections to host
  var hostConn = null;
  var hostFastConn = null;
  // Roster for UI (includes all players with isSelf flag)
  var roster = [];
  // Reusable typed buffers to avoid per-packet GC in hot 60Hz binary path (29 floats, backward-compatible with 28/24/16)
  var STATE_LEN = 29;
  var FAST_LABEL = 'ivm-fast';
  var MSG_STATE = 1;
  var MSG_TRAFFIC = 2;
  var MAX_TRAFFIC_SYNC = 26;
  var TRAFFIC_STRIDE = 7;
  var MAX_FAST_BUFFER_BYTES = 16384;
  var rxBuffer = new Float32Array(STATE_LEN);
  var rxBufferLegacy = new Float32Array(16);
  var txStateBuf = new ArrayBuffer(4 + STATE_LEN * 4);
  var txStateU8 = new Uint8Array(txStateBuf);
  var txStateF32 = new Float32Array(txStateBuf, 4, STATE_LEN);
  var trafficRxBuffer = new Float32Array(MAX_TRAFFIC_SYNC * TRAFFIC_STRIDE);
  var txTrafficBuf = new ArrayBuffer(4 + MAX_TRAFFIC_SYNC * TRAFFIC_STRIDE * 4);
  var txTrafficU8 = new Uint8Array(txTrafficBuf);
  var txTrafficF32 = new Float32Array(txTrafficBuf, 4, MAX_TRAFFIC_SYNC * TRAFFIC_STRIDE);
  var txStateSeq = 0;
  var txTrafficSeq = 0;
  var lastGuestSlotSeq = new Int32Array(MAX_PEERS);
  var lastTrafficRxSeq = -1;
  for (var _s = 0; _s < MAX_PEERS; _s++) lastGuestSlotSeq[_s] = -1;

  var QUICK_CALLOUTS_VALLEY = [
    '3-honk roll race!',
    'Meet at Downtown',
    'Drag Strip?',
    'Nice save!',
    'Watch out!',
    'Wait up!',
    'My bad!',
    'GG!'
  ];
  var QUICK_CALLOUTS_CIRCUIT = [
    'Rolling start!',
    'Grid start!',
    'Clean lap!',
    'Nice overtake!',
    'Watch out!',
    'Pit stop!',
    'My bad!',
    'GG!'
  ];
  function activeQuickCallouts() {
    return currentMapId === 1 ? QUICK_CALLOUTS_CIRCUIT : QUICK_CALLOUTS_VALLEY;
  }
  function mapNameFor(id) {
    return id === 1 ? 'N\u00dcRBURGRING GP' : 'IMPACT VALLEY';
  }
  function rebuildQuickWheelLabels() {
    var grid = document.getElementById('mp-qw-grid');
    if (!grid) return;
    var list = activeQuickCallouts();
    var btns = grid.querySelectorAll('.mp-qw-btn');
    for (var i = 0; i < btns.length && i < list.length; i++) {
      if (btns[i].lastChild) btns[i].lastChild.textContent = list[i];
    }
  }
  var quickWheelOpen = false;
  var quickWheelIndex = 0;
  var chatBarOpen = false;
  var lastChatSentMs = 0;

  function loadSavedName() {
    try {
      var saved = window.localStorage && window.localStorage.getItem('ivm_mp_name');
      if (saved && saved.trim()) return saved.trim().slice(0, 14);
    } catch (_) {}
    return 'Driver' + Math.floor(10 + Math.random() * 89);
  }

  function saveName(name) {
    var clean = (name || '').trim().replace(/[^a-zA-Z0-9 _\-]/g, '').slice(0, 14) || 'Driver';
    localName = clean;
    try {
      if (window.localStorage) window.localStorage.setItem('ivm_mp_name', clean);
    } catch (_) {}
    return clean;
  }

  function randomCode() {
    var out = '';
    for (var i = 0; i < 4; i++) {
      out += CODE_CHARS.charAt(Math.floor(Math.random() * CODE_CHARS.length));
    }
    return out;
  }

  function cleanRoomCode(raw) {
    return (raw || '').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 6);
  }

  function inviteUrlFor(code) {
    try {
      var u = new URL(window.location.href);
      u.searchParams.set('room', code);
      return u.toString();
    } catch (_) {
      return window.location.origin + window.location.pathname + '?room=' + code;
    }
  }

  function peerConfig() {
    return {
      debug: 0,
      config: { iceServers: ICE_SERVERS }
    };
  }

  function setStatus(text, isError) {
    var el = document.getElementById('mp-status');
    if (!el) return;
    el.textContent = text || '';
    el.classList.toggle('mp-err', Boolean(isError));
  }

  function updateUi() {
    var lobbyView = document.getElementById('mp-lobby-view');
    var roomView = document.getElementById('mp-room-view');
    var codeDisplay = document.getElementById('mp-room-code-text');
    var roleDisplay = document.getElementById('mp-role-pill');
    var trafficRow = document.getElementById('mp-traffic-row');
    var trafficCheckbox = document.getElementById('mp-traffic-toggle');
    var mapRow = document.getElementById('mp-map-row');
    var mapSelect = document.getElementById('mp-map-select');
    var mapBadge = document.getElementById('mp-map-badge');
    var rosterEl = document.getElementById('mp-roster');

    if (document.body) {
      document.body.classList.toggle('mp-connected', Boolean(connected));
    }
    if (!connected) {
      closeQuickWheel();
      closeChatBar();
    }
    if (lobbyView) lobbyView.style.display = connected ? 'none' : 'block';
    if (roomView) roomView.style.display = connected ? 'block' : 'none';
    if (codeDisplay) codeDisplay.textContent = roomCode;
    if (roleDisplay) roleDisplay.textContent = isHost ? 'HOST' : 'GUEST';
    if (trafficRow) trafficRow.style.display = isHost ? 'flex' : 'none';
    if (trafficCheckbox) trafficCheckbox.checked = !suppressTraffic;
    if (mapRow) mapRow.style.display = isHost ? 'flex' : 'none';
    if (mapSelect) mapSelect.value = String(currentMapId);
    if (mapBadge) mapBadge.textContent = mapNameFor(currentMapId);
    rebuildQuickWheelLabels();

    if (rosterEl) {
      rosterEl.innerHTML = '';
      for (var i = 0; i < roster.length; i++) {
        var p = roster[i];
        var row = document.createElement('div');
        row.className = 'mp-player-row';

        var left = document.createElement('div');
        left.className = 'mp-player-info';
        var dot = document.createElement('span');
        dot.className = 'mp-dot ' + (p.id === localId ? 'self' : 'peer');
        var label = document.createElement('span');
        label.textContent = p.name + (p.id === localId ? ' (You)' : '') + (p.host ? ' \u2605' : '');
        left.appendChild(dot);
        left.appendChild(label);
        row.appendChild(left);

        if (p.id !== localId) {
          var warpBtn = document.createElement('button');
          warpBtn.type = 'button';
          warpBtn.className = 'mp-mini-btn';
          warpBtn.textContent = 'WARP';
          (function (slot) {
            warpBtn.addEventListener('click', function () {
              if (callbacks && callbacks.onTeleport) callbacks.onTeleport(slot);
              closeModal();
            });
          })(p.slot);
          row.appendChild(warpBtn);
        }
        rosterEl.appendChild(row);
      }
    }
  }

  function openModal() {
    var modal = document.getElementById('mp-modal');
    if (modal) modal.style.display = 'flex';
    var nameInput = document.getElementById('mp-name-input');
    if (nameInput && !nameInput.value) nameInput.value = localName;
    updateUi();
  }

  function closeModal() {
    var modal = document.getElementById('mp-modal');
    if (modal) modal.style.display = 'none';
  }

  function allocateHostSlot() {
    var used = {};
    used[0] = true; // Host occupies slot 0
    guests.forEach(function (g) { used[g.slot] = true; });
    for (var s = 1; s < MAX_PEERS; s++) {
      if (!used[s]) return s;
    }
    return -1;
  }

  function buildHostRoster() {
    var list = [{ id: localId, name: localName, slot: 0, host: true }];
    guests.forEach(function (g) {
      list.push({ id: g.id, name: g.name, slot: g.slot, host: false });
    });
    roster = list;
    return list;
  }

  function broadcastFromHost(msg, excludeId) {
    guests.forEach(function (g, id) {
      if (id === excludeId) return;
      if (g.conn && g.conn.open) {
        try { g.conn.send(msg); } catch (_) {}
      }
    });
  }

  function isNewerSeq(seq, prev) {
    if (prev < 0) return true;
    var diff = (seq - prev) & 0xffff;
    return diff > 0 && diff < 0x8000;
  }

  function sendFastBuffer(conn, buf) {
    if (!conn || !conn.open) return false;
    var dc = conn.dataChannel;
    if (dc && dc.bufferedAmount > MAX_FAST_BUFFER_BYTES) return true; // drop frame instead of queuing latency
    try {
      conn.send(buf);
      return true;
    } catch (_) {
      return false;
    }
  }

  function toArrayBuffer(data) {
    if (!data) return null;
    if (data instanceof ArrayBuffer) return data;
    if (ArrayBuffer.isView(data)) {
      if (data.byteOffset === 0 && data.byteLength === data.buffer.byteLength) return data.buffer;
      return data.buffer.slice(data.byteOffset, data.byteOffset + data.byteLength);
    }
    return null;
  }

  function findRosterPeerBySlot(slot) {
    for (var i = 0; i < roster.length; i++) {
      if (roster[i].slot === slot) return roster[i];
    }
    return null;
  }

  function handleBinaryFromHost(raw) {
    var ab = toArrayBuffer(raw);
    if (!ab || ab.byteLength < 4) return;
    var u8 = new Uint8Array(ab);
    var type = u8[0];
    var seq = u8[2] | (u8[3] << 8);
    if (type === MSG_STATE) {
      var slot = u8[1];
      if (slot < 0 || slot >= MAX_PEERS || slot === localSlot) return;
      if (!isNewerSeq(seq, lastGuestSlotSeq[slot])) return;
      lastGuestSlotSeq[slot] = seq;
      var floats = Math.min(STATE_LEN, Math.floor((ab.byteLength - 4) / 4));
      if (floats < 16) return;
      var f32 = new Float32Array(ab, 4, floats);
      var info = findRosterPeerBySlot(slot);
      var peerId = info ? info.id : ('slot-' + slot);
      var peerName = info ? info.name : 'Driver';
      handleIncomingState(slot, peerId, peerName, f32);
    } else if (type === MSG_TRAFFIC) {
      if (!isNewerSeq(seq, lastTrafficRxSeq)) return;
      lastTrafficRxSeq = seq;
      var count = Math.min(MAX_TRAFFIC_SYNC, u8[1]);
      var neededBytes = 4 + count * TRAFFIC_STRIDE * 4;
      if (ab.byteLength < neededBytes) return;
      if (count > 0) {
        var tf32 = new Float32Array(ab, 4, count * TRAFFIC_STRIDE);
        for (var i = 0; i < count * TRAFFIC_STRIDE; i++) trafficRxBuffer[i] = tf32[i];
      }
      if (callbacks && callbacks.onTrafficState) {
        callbacks.onTrafficState(count, trafficRxBuffer);
      }
    }
  }

  function broadcastFastFromHost(buf, excludeId, fallbackJson) {
    guests.forEach(function (g, id) {
      if (id === excludeId) return;
      if (g.fastConn && g.fastConn.open) {
        sendFastBuffer(g.fastConn, buf);
      } else if (fallbackJson && g.conn && g.conn.open) {
        try { g.conn.send(fallbackJson); } catch (_) {}
      }
    });
  }

  function broadcastRoster() {
    var list = buildHostRoster();
    broadcastFromHost({ t: 'roster', peers: list, trafficOff: suppressTraffic, mapId: currentMapId }, null);
    updateUi();
  }

  function handleIncomingState(slot, peerId, name, arr) {
    if (!callbacks || !callbacks.onRemote || !arr || arr.length < 16) return;
    if (peerId === localId) return;
    if (arr.length >= 24) {
      var copyLen = Math.min(arr.length, STATE_LEN);
      for (var i = 0; i < copyLen; i++) rxBuffer[i] = arr[i];
      for (var k = copyLen; k < STATE_LEN; k++) rxBuffer[k] = 0;
      callbacks.onRemote(slot, peerId, name || 'Driver', rxBuffer);
    } else {
      for (var j = 0; j < 16; j++) rxBufferLegacy[j] = arr[j];
      callbacks.onRemote(slot, peerId, name || 'Driver', rxBufferLegacy);
    }
  }

  function sanitizeChat(raw) {
    if (raw == null) return '';
    return String(raw).replace(/[\r\n\t]+/g, ' ').trim().slice(0, 80);
  }

  function appendChatLine(author, text, isSelf, isQuick, isSystem) {
    var feed = document.getElementById('mp-chat-feed');
    if (!feed) return;
    var row = document.createElement('div');
    row.className = 'mp-chat-line'
      + (isQuick ? ' mp-chat-quick' : '')
      + (isSystem ? ' mp-chat-sys' : '');
    if (!isSystem && author) {
      var who = document.createElement('span');
      who.className = 'mp-chat-author' + (isSelf ? ' self' : '');
      who.textContent = author + ':';
      row.appendChild(who);
    }
    var body = document.createElement('span');
    body.textContent = text;
    row.appendChild(body);
    feed.appendChild(row);
    while (feed.children.length > 4) {
      feed.removeChild(feed.firstChild);
    }
    setTimeout(function () {
      row.style.opacity = '0';
      setTimeout(function () {
        if (row.parentNode === feed) feed.removeChild(row);
      }, 600);
    }, 8200);
  }

  function handleIncomingChat(slot, peerId, name, text, isQuick) {
    var clean = sanitizeChat(text);
    if (!clean) return;
    var isSelf = peerId === localId;
    appendChatLine(name || 'Driver', clean, isSelf, Boolean(isQuick), false);
    if (!isSelf && callbacks && callbacks.onChat) {
      callbacks.onChat(slot, name || 'Driver', clean, Boolean(isQuick));
    }
  }

  function sendChatMessage(rawText, isQuick) {
    if (!connected) return false;
    var clean = sanitizeChat(rawText);
    if (!clean) return false;
    var now = Date.now();
    if (now - lastChatSentMs < 420) return false;
    lastChatSentMs = now;
    appendChatLine(localName, clean, true, Boolean(isQuick), false);
    var payload = {
      t: 'chat',
      id: localId,
      name: localName,
      slot: localSlot,
      text: clean,
      quick: Boolean(isQuick)
    };
    if (isHost) {
      broadcastFromHost(payload, null);
    } else if (hostConn && hostConn.open) {
      try { hostConn.send(payload); } catch (_) {}
    }
    return true;
  }

  function renderQuickWheelFocus() {
    var grid = document.getElementById('mp-qw-grid');
    if (!grid) return;
    var btns = grid.querySelectorAll('.mp-qw-btn');
    for (var i = 0; i < btns.length; i++) {
      btns[i].classList.toggle('focused', i === quickWheelIndex);
    }
  }

  function openQuickWheel() {
    if (!connected) return;
    closeChatBar();
    quickWheelOpen = true;
    var wheel = document.getElementById('mp-quick-wheel');
    var btn = document.getElementById('mp-quick-toggle-btn');
    if (wheel) wheel.classList.add('open');
    if (btn) btn.classList.add('active');
    renderQuickWheelFocus();
  }

  function closeQuickWheel() {
    quickWheelOpen = false;
    var wheel = document.getElementById('mp-quick-wheel');
    var btn = document.getElementById('mp-quick-toggle-btn');
    if (wheel) wheel.classList.remove('open');
    if (btn) btn.classList.remove('active');
  }

  function toggleQuickWheel() {
    if (quickWheelOpen) closeQuickWheel();
    else openQuickWheel();
  }

  function openChatBar() {
    if (!connected) return;
    closeQuickWheel();
    chatBarOpen = true;
    var bar = document.getElementById('mp-chat-bar');
    var input = document.getElementById('mp-chat-input');
    var btn = document.getElementById('mp-chat-toggle-btn');
    if (bar) bar.classList.add('open');
    if (btn) btn.classList.add('active');
    if (input) {
      input.value = '';
      setTimeout(function () { try { input.focus(); } catch (_) {} }, 10);
    }
  }

  function closeChatBar() {
    chatBarOpen = false;
    var bar = document.getElementById('mp-chat-bar');
    var input = document.getElementById('mp-chat-input');
    var btn = document.getElementById('mp-chat-toggle-btn');
    if (bar) bar.classList.remove('open');
    if (btn) btn.classList.remove('active');
    if (input && document.activeElement === input) {
      try { input.blur(); } catch (_) {}
    }
  }

  function cleanupConnection(notifyGame) {
    connected = false;
    isHost = false;
    roomCode = '';
    roster = [];
    txStateSeq = 0;
    txTrafficSeq = 0;
    lastTrafficRxSeq = -1;
    for (var s = 0; s < MAX_PEERS; s++) lastGuestSlotSeq[s] = -1;
    guests.forEach(function (g) {
      try { if (g.fastConn) g.fastConn.close(); } catch (_) {}
      try { if (g.conn) g.conn.close(); } catch (_) {}
    });
    guests.clear();
    pendingFastConns.forEach(function (fc) {
      try { fc.close(); } catch (_) {}
    });
    pendingFastConns.clear();
    if (hostFastConn) {
      try { hostFastConn.close(); } catch (_) {}
      hostFastConn = null;
    }
    if (hostConn) {
      try { hostConn.close(); } catch (_) {}
      hostConn = null;
    }
    if (peer) {
      try { peer.destroy(); } catch (_) {}
      peer = null;
    }
    if (notifyGame && callbacks && callbacks.onLeave) {
      callbacks.onLeave();
    }
    updateUi();
  }

  function createRoom() {
    if (typeof window.Peer !== 'function') {
      setStatus('WebRTC library (PeerJS) failed to load.', true);
      return;
    }
    var nameInput = document.getElementById('mp-name-input');
    saveName(nameInput ? nameInput.value : localName);
    cleanupConnection(false);

    var code = randomCode();
    var targetPeerId = ROOM_PREFIX + code;
    setStatus('Creating room ' + code + '...', false);

    try {
      peer = new window.Peer(targetPeerId, peerConfig());
    } catch (err) {
      setStatus('Could not start WebRTC: ' + err.message, true);
      return;
    }

    peer.on('open', function (id) {
      isHost = true;
      connected = true;
      roomCode = code;
      localId = id;
      localSlot = 0;
      buildHostRoster();
      setStatus('Room ' + code + ' live! Share the code or link with friends.', false);
      updateUi();
      if (callbacks && callbacks.onEnter) {
        callbacks.onEnter(0, suppressTraffic, currentMapId);
      }
      closeModal();
    });

    function bindGuestFastConn(guest, fastConn) {
      guest.fastConn = fastConn;
      if (fastConn.dataChannel) fastConn.dataChannel.binaryType = 'arraybuffer';
      fastConn.on('open', function () {
        if (fastConn.dataChannel) fastConn.dataChannel.binaryType = 'arraybuffer';
      });
      fastConn.on('data', function (raw) {
        var ab = toArrayBuffer(raw);
        if (!ab || ab.byteLength < 4 + 16 * 4) return;
        var u8 = new Uint8Array(ab);
        if (u8[0] !== MSG_STATE) return;
        var seq = u8[2] | (u8[3] << 8);
        if (!isNewerSeq(seq, guest.lastStateSeq)) return;
        guest.lastStateSeq = seq;
        var floats = Math.min(STATE_LEN, Math.floor((ab.byteLength - 4) / 4));
        var f32 = new Float32Array(ab, 4, floats);
        handleIncomingState(guest.slot, guest.id, guest.name, f32);
        // Stamp authoritative guest slot and relay binary buffer to other guests
        u8[1] = guest.slot;
        broadcastFastFromHost(ab, guest.id, null);
      });
      var clearFast = function () {
        if (guest.fastConn === fastConn) guest.fastConn = null;
      };
      fastConn.on('close', clearFast);
      fastConn.on('error', clearFast);
    }

    peer.on('connection', function (conn) {
      if (conn.label === FAST_LABEL) {
        var existingGuest = guests.get(conn.peer);
        if (existingGuest) {
          bindGuestFastConn(existingGuest, conn);
        } else {
          pendingFastConns.set(conn.peer, conn);
          conn.on('close', function () {
            if (pendingFastConns.get(conn.peer) === conn) pendingFastConns.delete(conn.peer);
          });
        }
        return;
      }
      var slot = allocateHostSlot();
      if (slot < 0) {
        conn.on('open', function () {
          conn.send({ t: 'full' });
          setTimeout(function () { try { conn.close(); } catch (_) {} }, 150);
        });
        return;
      }
      var guest = { conn: conn, fastConn: null, id: conn.peer, name: 'Driver', slot: slot, lastStateSeq: -1 };
      guests.set(conn.peer, guest);
      var pendingFast = pendingFastConns.get(conn.peer);
      if (pendingFast) {
        pendingFastConns.delete(conn.peer);
        bindGuestFastConn(guest, pendingFast);
      }

      conn.on('open', function () {
        var list = buildHostRoster();
        try {
          conn.send({
            t: 'welcome',
            slot: slot,
            room: roomCode,
            trafficOff: suppressTraffic,
            mapId: currentMapId,
            peers: list
          });
        } catch (_) {}
        broadcastRoster();
      });

      conn.on('data', function (msg) {
        if (!msg || typeof msg !== 'object') return;
        if (msg.t === 'hello') {
          guest.name = (msg.name || 'Driver').toString().slice(0, 14);
          broadcastRoster();
          appendChatLine('', guest.name + ' joined the room', false, false, true);
        } else if (msg.t === 'chat' && typeof msg.text === 'string') {
          var cleanMsg = sanitizeChat(msg.text);
          if (cleanMsg) {
            handleIncomingChat(guest.slot, guest.id, guest.name, cleanMsg, Boolean(msg.quick));
            broadcastFromHost({
              t: 'chat',
              id: guest.id,
              name: guest.name,
              slot: guest.slot,
              text: cleanMsg,
              quick: Boolean(msg.quick)
            }, guest.id);
          }
        } else if (msg.t === 's' && Array.isArray(msg.d)) {
          handleIncomingState(guest.slot, guest.id, guest.name, msg.d);
          broadcastFromHost({
            t: 's',
            id: guest.id,
            name: guest.name,
            slot: guest.slot,
            d: msg.d
          }, guest.id);
        } else if (msg.t === 'bump') {
          if (msg.to === localId) {
            if (callbacks && callbacks.onBump) callbacks.onBump(msg.dvx, msg.dvz, msg.imp);
          } else {
            var target = guests.get(msg.to);
            if (target && target.conn && target.conn.open) {
              try { target.conn.send({ t: 'bump', dvx: msg.dvx, dvz: msg.dvz, imp: msg.imp }); } catch (_) {}
            }
          }
        }
      });

      var removeGuest = function () {
        if (!guests.has(conn.peer)) return;
        var removedSlot = guest.slot;
        var leftName = guest.name;
        try { if (guest.fastConn) guest.fastConn.close(); } catch (_) {}
        guests.delete(conn.peer);
        if (callbacks && callbacks.onRemoteLeft) callbacks.onRemoteLeft(removedSlot);
        broadcastFromHost({ t: 'left', slot: removedSlot, name: leftName }, null);
        appendChatLine('', (leftName || 'Driver') + ' left the room', false, false, true);
        broadcastRoster();
      };
      conn.on('close', removeGuest);
      conn.on('error', removeGuest);
    });

    peer.on('error', function (err) {
      if (err && err.type === 'unavailable-id' && !connected) {
        // Rare 4-char collision; retry once cleanly
        cleanupConnection(false);
        createRoom();
        return;
      }
      setStatus('Signaling error: ' + (err && err.message ? err.message : 'connection failed'), true);
    });
  }

  function joinRoom(rawCode) {
    if (typeof window.Peer !== 'function') {
      setStatus('WebRTC library (PeerJS) failed to load.', true);
      return;
    }
    var code = cleanRoomCode(rawCode);
    if (code.length < 4) {
      setStatus('Enter a 4-character room code.', true);
      return;
    }
    var nameInput = document.getElementById('mp-name-input');
    saveName(nameInput ? nameInput.value : localName);
    cleanupConnection(false);

    setStatus('Connecting to room ' + code + '...', false);
    var hostPeerId = ROOM_PREFIX + code;

    try {
      peer = new window.Peer(undefined, peerConfig());
    } catch (err) {
      setStatus('Could not start WebRTC: ' + err.message, true);
      return;
    }

    var joinTimeout = setTimeout(function () {
      if (!connected) {
        setStatus('Room ' + code + ' did not respond. Check the code or firewall.', true);
        cleanupConnection(false);
      }
    }, 12000);

    peer.on('open', function (id) {
      localId = id;
      hostConn = peer.connect(hostPeerId, { label: 'ivm-ctrl', reliable: true, serialization: 'json' });
      try {
        hostFastConn = peer.connect(hostPeerId, { label: FAST_LABEL, reliable: false, serialization: 'raw' });
        hostFastConn.on('open', function () {
          if (hostFastConn && hostFastConn.dataChannel) {
            hostFastConn.dataChannel.binaryType = 'arraybuffer';
          }
        });
        hostFastConn.on('data', handleBinaryFromHost);
        hostFastConn.on('close', function () { hostFastConn = null; });
        hostFastConn.on('error', function () { hostFastConn = null; });
      } catch (_) {
        hostFastConn = null;
      }

      hostConn.on('open', function () {
        try { hostConn.send({ t: 'hello', name: localName }); } catch (_) {}
      });

      hostConn.on('data', function (msg) {
        if (!msg || typeof msg !== 'object') return;
        if (msg.t === 'full') {
          clearTimeout(joinTimeout);
          setStatus('Room ' + code + ' is full (8 players max).', true);
          cleanupConnection(false);
        } else if (msg.t === 'welcome') {
          clearTimeout(joinTimeout);
          isHost = false;
          connected = true;
          roomCode = msg.room || code;
          localSlot = msg.slot || 1;
          suppressTraffic = Boolean(msg.trafficOff);
          currentMapId = (msg.mapId === 1) ? 1 : 0;
          roster = Array.isArray(msg.peers) ? msg.peers : [];
          setStatus('Joined room ' + roomCode + ' on ' + mapNameFor(currentMapId) + '!', false);
          updateUi();
          if (callbacks && callbacks.onEnter) {
            callbacks.onEnter(localSlot, suppressTraffic, currentMapId);
          }
          closeModal();
        } else if (msg.t === 'roster') {
          roster = Array.isArray(msg.peers) ? msg.peers : roster;
          if (typeof msg.trafficOff === 'boolean' && msg.trafficOff !== suppressTraffic) {
            suppressTraffic = msg.trafficOff;
            if (callbacks && callbacks.onTraffic) callbacks.onTraffic(suppressTraffic);
          }
          if (typeof msg.mapId === 'number' && msg.mapId !== currentMapId) {
            currentMapId = msg.mapId === 1 ? 1 : 0;
            appendChatLine('', 'Host switched map to ' + mapNameFor(currentMapId), false, false, true);
            if (callbacks && callbacks.onMapChange) callbacks.onMapChange(currentMapId, localSlot);
          }
          updateUi();
        } else if (msg.t === 'map' && typeof msg.mapId === 'number') {
          var nextMap = msg.mapId === 1 ? 1 : 0;
          if (nextMap !== currentMapId) {
            currentMapId = nextMap;
            updateUi();
            appendChatLine('', 'Host switched map to ' + mapNameFor(currentMapId), false, false, true);
            if (callbacks && callbacks.onMapChange) callbacks.onMapChange(currentMapId, localSlot);
          }
        } else if (msg.t === 's' && Array.isArray(msg.d)) {
          handleIncomingState(msg.slot, msg.id, msg.name, msg.d);
        } else if (msg.t === 'left') {
          if (typeof msg.slot === 'number' && msg.slot >= 0 && msg.slot < MAX_PEERS) {
            lastGuestSlotSeq[msg.slot] = -1;
          }
          if (callbacks && callbacks.onRemoteLeft) callbacks.onRemoteLeft(msg.slot);
          if (msg.name) appendChatLine('', msg.name + ' left the room', false, false, true);
        } else if (msg.t === 'chat' && typeof msg.text === 'string') {
          handleIncomingChat(msg.slot, msg.id, msg.name, msg.text, Boolean(msg.quick));
        } else if (msg.t === 'w' && typeof msg.sec === 'number') {
          if (callbacks && callbacks.onWeather) callbacks.onWeather(msg.sec);
        } else if (msg.t === 'bump') {
          if (callbacks && callbacks.onBump) callbacks.onBump(msg.dvx, msg.dvz, msg.imp);
        }
      });

      var onDisconnect = function () {
        clearTimeout(joinTimeout);
        if (connected) {
          setStatus('Host closed room ' + roomCode + '.', true);
          cleanupConnection(true);
          openModal();
        }
      };
      hostConn.on('close', onDisconnect);
      hostConn.on('error', onDisconnect);
    });

    peer.on('error', function (err) {
      clearTimeout(joinTimeout);
      var msg = (err && err.type === 'peer-unavailable')
        ? 'Room ' + code + ' was not found.'
        : 'Connection error: ' + (err && err.message ? err.message : 'failed');
      setStatus(msg, true);
      cleanupConnection(false);
    });
  }

  // Expose bridge hooks for TeaVM WebMultiplayerBridge.java
  window.__ivmMpBind = function (cb) {
    callbacks = cb;
  };
  window.__ivmMpConnected = function () { return connected; };
  window.__ivmMpIsHost = function () { return connected && isHost; };
  window.__ivmMpPeerCount = function () { return connected ? Math.max(1, roster.length) : 0; };
  window.__ivmMpOpenModal = openModal;
  window.__ivmMpSetTrafficEnabled = function (enabled) {
    if (!connected || !isHost) return;
    var nextSuppressed = !Boolean(enabled);
    if (nextSuppressed === suppressTraffic) return;
    suppressTraffic = nextSuppressed;
    updateUi();
    broadcastRoster();
  };
  window.__ivmMpStatusText = function () {
    if (!connected) return '';
    var count = Math.max(1, roster.length);
    return 'ROOM ' + roomCode + '  \u2022  ' + mapNameFor(currentMapId) + '  \u2022  '
      + count + (count === 1 ? ' DRIVER' : ' DRIVERS');
  };
  window.__ivmMpSetMap = function (mapId) {
    var nextMap = mapId === 1 ? 1 : 0;
    var changed = nextMap !== currentMapId;
    currentMapId = nextMap;
    updateUi();
    if (changed && connected && isHost) {
      broadcastFromHost({ t: 'map', mapId: currentMapId }, null);
      broadcastRoster();
      appendChatLine('', 'Switched room map to ' + mapNameFor(currentMapId), false, false, true);
    }
  };

  window.__ivmMpSendState = function (float32Arr) {
    if (!connected || !float32Arr) return;
    var len = Math.min(STATE_LEN, float32Arr.length);
    txStateSeq = (txStateSeq + 1) & 0xffff;
    txStateU8[0] = MSG_STATE;
    txStateU8[1] = localSlot & 0xff;
    txStateU8[2] = txStateSeq & 0xff;
    txStateU8[3] = (txStateSeq >>> 8) & 0xff;
    for (var i = 0; i < len; i++) txStateF32[i] = float32Arr[i];
    for (var k = len; k < STATE_LEN; k++) txStateF32[k] = 0;

    if (isHost) {
      if (guests.size === 0) return;
      var anyFallback = false;
      guests.forEach(function (g) {
        if (!g.fastConn || !g.fastConn.open) anyFallback = true;
      });
      var fallbackJson = null;
      if (anyFallback) {
        var arr = new Array(len);
        for (var j = 0; j < len; j++) {
          var val = float32Arr[j];
          if (j === 11 || j === 12 || j === 13 || j === 15 || j === 21 || j === 22 || j === 23) {
            arr[j] = Math.round(val);
          } else {
            arr[j] = Math.round(val * 1000) / 1000;
          }
        }
        fallbackJson = { t: 's', id: localId, name: localName, slot: 0, d: arr };
      }
      broadcastFastFromHost(txStateBuf, null, fallbackJson);
    } else if (hostFastConn && hostFastConn.open) {
      sendFastBuffer(hostFastConn, txStateBuf);
    } else if (hostConn && hostConn.open) {
      var gArr = new Array(len);
      for (var m = 0; m < len; m++) {
        var gv = float32Arr[m];
        if (m === 11 || m === 12 || m === 13 || m === 15 || m === 21 || m === 22 || m === 23) {
          gArr[m] = Math.round(gv);
        } else {
          gArr[m] = Math.round(gv * 1000) / 1000;
        }
      }
      try { hostConn.send({ t: 's', d: gArr }); } catch (_) {}
    }
  };

  window.__ivmMpSendTraffic = function (count, float32Arr) {
    if (!connected || !isHost || guests.size === 0) return;
    var n = Math.max(0, Math.min(MAX_TRAFFIC_SYNC, count | 0));
    txTrafficSeq = (txTrafficSeq + 1) & 0xffff;
    txTrafficU8[0] = MSG_TRAFFIC;
    txTrafficU8[1] = n & 0xff;
    txTrafficU8[2] = txTrafficSeq & 0xff;
    txTrafficU8[3] = (txTrafficSeq >>> 8) & 0xff;
    var floats = n * TRAFFIC_STRIDE;
    if (floats > 0 && float32Arr) {
      for (var i = 0; i < floats; i++) txTrafficF32[i] = float32Arr[i];
    }
    var byteLen = 4 + floats * 4;
    var slice = new Uint8Array(txTrafficBuf, 0, byteLen);
    broadcastFastFromHost(slice, null, null);
  };

  window.__ivmMpSendChat = function (text, isQuick) {
    return sendChatMessage(text, Boolean(isQuick));
  };

  // Gamepad Quick-Chat Wheel controls (GP_A=0, GP_B=1, LEFT=9, RIGHT=10, DOWN=11, UP=13)
  window.__ivmMpGamepadQuickChat = function (button) {
    if (!connected) return false;
    if (!quickWheelOpen) {
      if (button === 13) {
        openQuickWheel();
        return true;
      }
      return false;
    }
    if (button === 0) {
      sendChatMessage(activeQuickCallouts()[quickWheelIndex], true);
      closeQuickWheel();
      return true;
    }
    if (button === 1) {
      closeQuickWheel();
      return true;
    }
    if (button === 9) { quickWheelIndex = quickWheelIndex ^ 1; renderQuickWheelFocus(); return true; }
    if (button === 10) { quickWheelIndex = quickWheelIndex ^ 1; renderQuickWheelFocus(); return true; }
    if (button === 13) { quickWheelIndex = (quickWheelIndex + 6) % 8; renderQuickWheelFocus(); return true; }
    if (button === 11) { quickWheelIndex = (quickWheelIndex + 2) % 8; renderQuickWheelFocus(); return true; }
    return true;
  };

  window.__ivmMpSendBump = function (targetPeerId, dvx, dvz, imp) {
    if (!connected || !targetPeerId) return;
    if (isHost) {
      var target = guests.get(targetPeerId);
      if (target && target.conn && target.conn.open) {
        try { target.conn.send({ t: 'bump', dvx: dvx, dvz: dvz, imp: imp }); } catch (_) {}
      }
    } else if (hostConn && hostConn.open) {
      try { hostConn.send({ t: 'bump', to: targetPeerId, dvx: dvx, dvz: dvz, imp: imp }); } catch (_) {}
    }
  };

  window.__ivmMpSendWeather = function (elapsedSeconds) {
    if (!connected || !isHost || guests.size === 0) return;
    broadcastFromHost({ t: 'w', sec: Math.round(elapsedSeconds * 10) / 10 }, null);
  };

  // Wire DOM controls once document is ready
  function initDom() {
    var closeBtn = document.getElementById('mp-close');
    var modal = document.getElementById('mp-modal');
    var createBtn = document.getElementById('mp-create-btn');
    var joinBtn = document.getElementById('mp-join-btn');
    var codeInput = document.getElementById('mp-code-input');
    var nameInput = document.getElementById('mp-name-input');
    var copyBtn = document.getElementById('mp-copy-btn');
    var leaveBtn = document.getElementById('mp-leave-btn');
    var trafficCheckbox = document.getElementById('mp-traffic-toggle');
    var mapSelect = document.getElementById('mp-map-select');
    var quickToggleBtn = document.getElementById('mp-quick-toggle-btn');
    var chatToggleBtn = document.getElementById('mp-chat-toggle-btn');
    var chatInput = document.getElementById('mp-chat-input');
    var chatSendBtn = document.getElementById('mp-chat-send-btn');
    var qwGrid = document.getElementById('mp-qw-grid');

    if (qwGrid && qwGrid.children.length === 0) {
      var initialCallouts = activeQuickCallouts();
      for (var q = 0; q < initialCallouts.length; q++) {
        (function (idx) {
          var btn = document.createElement('button');
          btn.type = 'button';
          btn.className = 'mp-qw-btn';
          btn.innerHTML = '<span class="mp-qw-num">' + (idx + 1) + '</span><span></span>';
          btn.lastChild.textContent = initialCallouts[idx];
          btn.addEventListener('click', function () {
            sendChatMessage(activeQuickCallouts()[idx], true);
            closeQuickWheel();
          });
          qwGrid.appendChild(btn);
        })(q);
      }
    }
    if (quickToggleBtn) {
      quickToggleBtn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        toggleQuickWheel();
      });
    }
    if (chatToggleBtn) {
      chatToggleBtn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        if (chatBarOpen) closeChatBar();
        else openChatBar();
      });
    }
    var submitChatInput = function () {
      if (!chatInput) return;
      var text = sanitizeChat(chatInput.value);
      if (text) sendChatMessage(text, false);
      closeChatBar();
    };
    if (chatSendBtn) {
      chatSendBtn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        submitChatInput();
      });
    }
    if (chatInput) {
      chatInput.addEventListener('keydown', function (ev) {
        ev.stopPropagation();
        if (ev.key === 'Enter') {
          ev.preventDefault();
          submitChatInput();
        } else if (ev.key === 'Escape') {
          ev.preventDefault();
          closeChatBar();
        }
      });
    }
    window.addEventListener('keydown', function (ev) {
      if (!connected || !document.body || !document.body.classList.contains('driving')) return;
      var tag = document.activeElement ? document.activeElement.tagName : '';
      if (tag === 'INPUT' || tag === 'TEXTAREA') return;
      if (ev.code === 'KeyG' && !ev.repeat && !ev.ctrlKey && !ev.altKey) {
        ev.preventDefault();
        ev.stopImmediatePropagation();
        toggleQuickWheel();
      } else if (ev.code === 'Enter' && !ev.repeat) {
        ev.preventDefault();
        ev.stopImmediatePropagation();
        openChatBar();
      } else if (quickWheelOpen) {
        if (ev.code === 'Escape') {
          ev.preventDefault();
          ev.stopImmediatePropagation();
          closeQuickWheel();
        } else if (ev.key >= '1' && ev.key <= '8') {
          ev.preventDefault();
          ev.stopImmediatePropagation();
          var idx = parseInt(ev.key, 10) - 1;
          sendChatMessage(activeQuickCallouts()[idx], true);
          closeQuickWheel();
        }
      }
    }, true);

    if (nameInput) nameInput.value = localName;
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (modal) {
      modal.addEventListener('click', function (ev) {
        if (ev.target === modal) closeModal();
      });
    }
    if (createBtn) createBtn.addEventListener('click', createRoom);
    if (joinBtn) {
      joinBtn.addEventListener('click', function () {
        joinRoom(codeInput ? codeInput.value : '');
      });
    }
    if (codeInput) {
      codeInput.addEventListener('keydown', function (ev) {
        if (ev.key === 'Enter') joinRoom(codeInput.value);
      });
    }
    if (copyBtn) {
      copyBtn.addEventListener('click', function () {
        var url = inviteUrlFor(roomCode);
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(url).then(function () {
            setStatus('Invite link copied to clipboard!', false);
          }).catch(function () {
            setStatus('Share link: ' + url, false);
          });
        } else {
          setStatus('Share link: ' + url, false);
        }
      });
    }
    if (leaveBtn) {
      leaveBtn.addEventListener('click', function () {
        cleanupConnection(true);
        setStatus('Left multiplayer room.', false);
      });
    }
    if (trafficCheckbox) {
      trafficCheckbox.addEventListener('change', function () {
        if (!isHost) return;
        suppressTraffic = !trafficCheckbox.checked;
        if (callbacks && callbacks.onTraffic) callbacks.onTraffic(suppressTraffic);
        broadcastRoster();
      });
    }
    if (mapSelect) {
      mapSelect.addEventListener('change', function () {
        if (!isHost) return;
        var nextMap = parseInt(mapSelect.value, 10) === 1 ? 1 : 0;
        if (nextMap === currentMapId) return;
        currentMapId = nextMap;
        updateUi();
        broadcastFromHost({ t: 'map', mapId: currentMapId }, null);
        broadcastRoster();
        appendChatLine('', 'Switched room map to ' + mapNameFor(currentMapId), false, false, true);
        if (callbacks && callbacks.onMapChange) callbacks.onMapChange(currentMapId, localSlot);
        closeModal();
      });
    }

    // Check ?room=XXXX invite link on load
    try {
      var params = new URLSearchParams(window.location.search);
      var invite = cleanRoomCode(params.get('room'));
      if (invite.length >= 4 && codeInput) {
        codeInput.value = invite;
        setStatus('Invited to room ' + invite + ' — click JOIN ROOM to connect!', false);
        openModal();
      }
    } catch (_) {}

    window.addEventListener('beforeunload', function () {
      cleanupConnection(false);
    });
    updateUi();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDom);
  } else {
    initDom();
  }
})();
