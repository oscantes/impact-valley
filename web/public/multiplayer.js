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

  // Host tracks guest connections: Map<peerId, { conn, id, name, slot }>
  var guests = new Map();
  // Guest tracks single connection to host
  var hostConn = null;
  // Roster for UI (excludes self? includes all players with isSelf flag)
  var roster = [];
  // Reusable Float32Array to avoid per-packet GC in hot 25Hz path
  var rxBuffer = new Float32Array(16);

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
    var fab = document.getElementById('mp-fab');
    var lobbyView = document.getElementById('mp-lobby-view');
    var roomView = document.getElementById('mp-room-view');
    var codeDisplay = document.getElementById('mp-room-code-text');
    var roleDisplay = document.getElementById('mp-role-pill');
    var trafficRow = document.getElementById('mp-traffic-row');
    var trafficCheckbox = document.getElementById('mp-traffic-toggle');
    var rosterEl = document.getElementById('mp-roster');

    if (fab) {
      if (connected) {
        var count = Math.max(1, roster.length);
        fab.textContent = 'MP \u2022 ' + roomCode + ' (' + count + ')';
        fab.classList.add('mp-live');
      } else {
        fab.textContent = 'MULTIPLAYER';
        fab.classList.remove('mp-live');
      }
    }
    if (lobbyView) lobbyView.style.display = connected ? 'none' : 'block';
    if (roomView) roomView.style.display = connected ? 'block' : 'none';
    if (codeDisplay) codeDisplay.textContent = roomCode;
    if (roleDisplay) roleDisplay.textContent = isHost ? 'HOST' : 'GUEST';
    if (trafficRow) trafficRow.style.display = isHost ? 'flex' : 'none';
    if (trafficCheckbox) trafficCheckbox.checked = !suppressTraffic;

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

  function broadcastRoster() {
    var list = buildHostRoster();
    broadcastFromHost({ t: 'roster', peers: list, trafficOff: suppressTraffic }, null);
    updateUi();
  }

  function handleIncomingState(slot, peerId, name, arr) {
    if (!callbacks || !callbacks.onRemote || !arr || arr.length < 16) return;
    if (peerId === localId) return;
    for (var i = 0; i < 16; i++) rxBuffer[i] = arr[i];
    callbacks.onRemote(slot, peerId, name || 'Driver', rxBuffer);
  }

  function cleanupConnection(notifyGame) {
    connected = false;
    isHost = false;
    roomCode = '';
    roster = [];
    guests.forEach(function (g) {
      try { if (g.conn) g.conn.close(); } catch (_) {}
    });
    guests.clear();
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
        callbacks.onEnter(0, suppressTraffic);
      }
      closeModal();
    });

    peer.on('connection', function (conn) {
      var slot = allocateHostSlot();
      if (slot < 0) {
        conn.on('open', function () {
          conn.send({ t: 'full' });
          setTimeout(function () { try { conn.close(); } catch (_) {} }, 150);
        });
        return;
      }
      var guest = { conn: conn, id: conn.peer, name: 'Driver', slot: slot };
      guests.set(conn.peer, guest);

      conn.on('open', function () {
        var list = buildHostRoster();
        try {
          conn.send({
            t: 'welcome',
            slot: slot,
            room: roomCode,
            trafficOff: suppressTraffic,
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
        guests.delete(conn.peer);
        if (callbacks && callbacks.onRemoteLeft) callbacks.onRemoteLeft(removedSlot);
        broadcastFromHost({ t: 'left', slot: removedSlot }, null);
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
      hostConn = peer.connect(hostPeerId, { reliable: true, serialization: 'json' });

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
          roster = Array.isArray(msg.peers) ? msg.peers : [];
          setStatus('Joined room ' + roomCode + '!', false);
          updateUi();
          if (callbacks && callbacks.onEnter) {
            callbacks.onEnter(localSlot, suppressTraffic);
          }
          closeModal();
        } else if (msg.t === 'roster') {
          roster = Array.isArray(msg.peers) ? msg.peers : roster;
          if (typeof msg.trafficOff === 'boolean' && msg.trafficOff !== suppressTraffic) {
            suppressTraffic = msg.trafficOff;
            if (callbacks && callbacks.onTraffic) callbacks.onTraffic(suppressTraffic);
          }
          updateUi();
        } else if (msg.t === 's' && Array.isArray(msg.d)) {
          handleIncomingState(msg.slot, msg.id, msg.name, msg.d);
        } else if (msg.t === 'left') {
          if (callbacks && callbacks.onRemoteLeft) callbacks.onRemoteLeft(msg.slot);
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

  window.__ivmMpSendState = function (float32Arr) {
    if (!connected || !float32Arr) return;
    var arr = new Array(16);
    for (var i = 0; i < 16; i++) {
      var val = float32Arr[i];
      // Quantize floats to 3 decimals for compact JSON packets
      arr[i] = i >= 11 ? Math.round(val * 1000) / 1000 : Math.round(val * 1000) / 1000;
    }
    if (isHost) {
      if (guests.size === 0) return;
      broadcastFromHost({ t: 's', id: localId, name: localName, slot: 0, d: arr }, null);
    } else if (hostConn && hostConn.open) {
      try { hostConn.send({ t: 's', d: arr }); } catch (_) {}
    }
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
    var fab = document.getElementById('mp-fab');
    var closeBtn = document.getElementById('mp-close');
    var modal = document.getElementById('mp-modal');
    var createBtn = document.getElementById('mp-create-btn');
    var joinBtn = document.getElementById('mp-join-btn');
    var codeInput = document.getElementById('mp-code-input');
    var nameInput = document.getElementById('mp-name-input');
    var copyBtn = document.getElementById('mp-copy-btn');
    var leaveBtn = document.getElementById('mp-leave-btn');
    var trafficCheckbox = document.getElementById('mp-traffic-toggle');

    if (nameInput) nameInput.value = localName;
    if (fab) fab.addEventListener('click', openModal);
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
