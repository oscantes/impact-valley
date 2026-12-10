package com.impactvalley.web;

import com.impactvalley.mobile.GameController;
import com.impactvalley.mobile.RemotePlayer;
import com.impactvalley.mobile.RoadNetwork;
import com.impactvalley.mobile.Simulation;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;

/** Bridges TeaVM GameController with the browser WebRTC P2P engine (multiplayer.js). */
public final class WebMultiplayerBridge {
    private static final double STATE_INTERVAL_60HZ_MS = 16.0; // 60 Hz for <= 4 drivers
    private static final double STATE_INTERVAL_45HZ_MS = 22.0; // ~45 Hz for 5-6 drivers
    private static final double STATE_INTERVAL_33HZ_MS = 30.0; // ~33 Hz for 7-8 drivers
    private static final double RAF_PACING_TOLERANCE_MS = 1.5;
    private static final double TRAFFIC_INTERVAL_MS = 50.0; // 20 Hz host-authoritative AI traffic
    private static final double WEATHER_INTERVAL_MS = 2000.0;
    private static final int MAX_SYNCED_TRAFFIC = 26;

    private final GameController controller;
    private final float[] statePacket = new float[29];
    private final float[] trafficPacket = new float[MAX_SYNCED_TRAFFIC * Simulation.TRAFFIC_NET_STRIDE];
    private final float[] trafficRxJava = new float[MAX_SYNCED_TRAFFIC * Simulation.TRAFFIC_NET_STRIDE];
    private double lastStateSentMs;
    private double lastTrafficSentMs;
    private double lastWeatherSentMs;
    private int lastSentTrafficCount = -1;
    private int lastSentBumpSeq;
    private boolean lastReportedConnected;
    private String lastReportedStatus = "";

    public WebMultiplayerBridge(GameController controller) {
        this.controller = controller;
        this.controller.overlay.setMultiplayerAvailable(true);
        jsBind(
                this::onRoomEntered,
                this::onRoomLeft,
                this::onTrafficOptionChanged,
                this::onMapChanged,
                this::onRemoteState,
                this::onRemoteLeft,
                this::onRemoteBump,
                this::onWeatherSync,
                this::onTeleportRequest,
                this::onRemoteChat,
                this::onRemoteTraffic);
        jsSetMap(RoadNetwork.activeMap());
        syncOverlayStatus();
    }

    public void openModal() {
        jsSetMap(RoadNetwork.activeMap());
        jsOpenModal();
    }

    public void notifyLocalMapChanged(int mapId) {
        jsSetMap(mapId);
    }

    public void notifyLocalTrafficEnabled(boolean enabled) {
        jsSetTrafficEnabled(enabled);
    }

    private void syncOverlayStatus() {
        boolean connected = jsIsConnected();
        String status = connected ? jsStatusText() : "";
        if (status == null) status = "";
        if (connected != lastReportedConnected || !status.equals(lastReportedStatus)) {
            lastReportedConnected = connected;
            lastReportedStatus = status;
            controller.overlay.setMultiplayerStatus(connected, status);
        }
    }

    public boolean onGamepadQuickChat(int button) {
        return jsIsConnected() && jsHandleGamepadQuickChat(button);
    }

    private double activeStateIntervalMs() {
        int peers = jsPeerCount();
        if (peers <= 4) return STATE_INTERVAL_60HZ_MS;
        if (peers <= 6) return STATE_INTERVAL_45HZ_MS;
        return STATE_INTERVAL_33HZ_MS;
    }

    public void tick(double nowMs) {
        syncOverlayStatus();
        if (!jsIsConnected()) return;
        double stateInterval = activeStateIntervalMs();
        if ((controller.overlay.isDriving() || controller.overlay.isInGameMenu())
                && nowMs - lastStateSentMs >= stateInterval - RAF_PACING_TOLERANCE_MS) {
            lastStateSentMs = nowMs;
            Simulation sim = controller.simulation;
            Simulation.Car car = sim.car;
            statePacket[0] = car.x;
            statePacket[1] = car.y;
            statePacket[2] = car.z;
            statePacket[3] = sim.carVx();
            statePacket[4] = sim.carVy();
            statePacket[5] = sim.carVz();
            statePacket[6] = car.yaw;
            statePacket[7] = car.pitch;
            statePacket[8] = car.roll;
            statePacket[9] = car.visualSteerAngle;
            statePacket[10] = car.speedKmh;
            statePacket[11] = car.vehicleType;
            statePacket[12] = controller.renderer.paintIndex;
            statePacket[13] = sim.detachedPartsBitmask();
            statePacket[14] = Math.max(0f, Math.min(1f, 1f - car.structuralHealth));
            int flags = (car.brakeLight ? 1 : 0)
                    | (sim.weather.headlightsRequired() ? 2 : 0)
                    | (controller.isHornActive() ? 4 : 0)
                    | (car.engineRunning ? 8 : 0);
            statePacket[15] = flags;
            statePacket[16] = car.rpm;
            statePacket[17] = controller.currentThrottle();
            statePacket[18] = car.turboSpool;
            statePacket[19] = Math.max(Math.max(car.tireSlip[0], car.tireSlip[1]),
                    Math.max(car.tireSlip[2], car.tireSlip[3]));
            statePacket[20] = car.engineTemperature;
            statePacket[21] = sim.packRegionDamage();
            int wheelVisual = Math.max(car.upgradeBrakes, car.upgradeTires);
            statePacket[22] = RemotePlayer.packVisualUpgrades(
                    car.upgradeTurbo, car.upgradeAero, car.upgradeStructure,
                    wheelVisual, car.aeroDamage);
            statePacket[23] = car.damageEventSeq & 0x7fffff;
            statePacket[24] = car.frontWheelOffsetMm;
            statePacket[25] = car.rearWheelOffsetMm;
            statePacket[26] = car.frontRideHeightMm;
            statePacket[27] = car.rearRideHeightMm;
            statePacket[28] = sim.carYawRate();
            jsSendState(Float32Array.fromJavaArray(statePacket));

            if (sim.lastRemoteBump.sequence != lastSentBumpSeq) {
                lastSentBumpSeq = sim.lastRemoteBump.sequence;
                jsSendBump(sim.lastRemoteBump.targetPeerId,
                        sim.lastRemoteBump.dvx,
                        sim.lastRemoteBump.dvz,
                        sim.lastRemoteBump.impactStrength);
            }
        }
        if (jsIsHost() && nowMs - lastTrafficSentMs >= TRAFFIC_INTERVAL_MS - RAF_PACING_TOLERANCE_MS) {
            lastTrafficSentMs = nowMs;
            int activeCount;
            synchronized (controller.simulation) {
                activeCount = controller.simulation.packActiveTrafficState(trafficPacket);
            }
            if (activeCount > 0 || lastSentTrafficCount > 0) {
                lastSentTrafficCount = activeCount;
                jsSendTraffic(activeCount, Float32Array.fromJavaArray(trafficPacket));
            }
        }
        if (jsIsHost() && nowMs - lastWeatherSentMs >= WEATHER_INTERVAL_MS) {
            lastWeatherSentMs = nowMs;
            jsSendWeather(controller.simulation.weather.elapsedSeconds());
        }
    }

    private void onRoomEntered(int slotIndex, boolean suppressTraffic, int mapId) {
        syncOverlayStatus();
        controller.enterMultiplayerRoom(slotIndex, suppressTraffic, mapId);
    }

    private void onRoomLeft() {
        syncOverlayStatus();
        controller.leaveMultiplayerRoom();
    }

    private void onTrafficOptionChanged(boolean suppressTraffic) {
        controller.setMultiplayerTrafficSuppressed(suppressTraffic);
    }

    private void onMapChanged(int mapId, int slotIndex) {
        syncOverlayStatus();
        controller.applyMultiplayerMap(mapId, slotIndex);
    }

    private void onRemoteState(int slot, String peerId, String name, Float32Array pkt) {
        if (pkt == null || pkt.getLength() < 16) return;
        int flags = Math.round(pkt.get(15));
        if (pkt.getLength() >= 24) {
            controller.applyRemotePlayerState(
                    slot, peerId, name,
                    pkt.get(0), pkt.get(1), pkt.get(2),
                    pkt.get(3), pkt.get(4), pkt.get(5),
                    pkt.get(6), pkt.get(7), pkt.get(8),
                    pkt.get(9), pkt.get(10),
                    Math.round(pkt.get(11)),
                    Math.round(pkt.get(12)),
                    Math.round(pkt.get(13)),
                    pkt.get(14),
                    (flags & 1) != 0,
                    (flags & 2) != 0,
                    (flags & 4) != 0,
                    (flags & 8) != 0,
                    pkt.get(16), pkt.get(17),
                    pkt.get(18), pkt.get(19),
                    pkt.get(20), Math.round(pkt.get(21)),
                    Math.round(pkt.get(22)), Math.round(pkt.get(23)),
                    pkt.getLength() >= 26 ? Math.round(pkt.get(24)) : 0,
                    pkt.getLength() >= 26 ? Math.round(pkt.get(25)) : 0,
                    pkt.getLength() >= 28 ? Math.round(pkt.get(26)) : 0,
                    pkt.getLength() >= 28 ? Math.round(pkt.get(27)) : 0,
                    pkt.getLength() >= 29 ? pkt.get(28) : 0f);
        } else {
            controller.applyRemotePlayerState(
                    slot, peerId, name,
                    pkt.get(0), pkt.get(1), pkt.get(2),
                    pkt.get(3), pkt.get(4), pkt.get(5),
                    pkt.get(6), pkt.get(7), pkt.get(8),
                    pkt.get(9), pkt.get(10),
                    Math.round(pkt.get(11)),
                    Math.round(pkt.get(12)),
                    Math.round(pkt.get(13)),
                    pkt.get(14),
                    (flags & 1) != 0,
                    (flags & 2) != 0);
        }
    }

    private void onRemoteLeft(int slot) {
        controller.removeRemotePlayer(slot);
    }

    private void onRemoteBump(float dvx, float dvz, float impactStrength) {
        controller.applyRemoteBump(dvx, dvz, impactStrength);
    }

    private void onWeatherSync(double hostElapsedSeconds) {
        controller.syncWeatherElapsed(hostElapsedSeconds);
    }

    private void onTeleportRequest(int slot) {
        controller.teleportToRemotePlayer(slot);
    }

    private void onRemoteChat(int slot, String name, String text, boolean isQuick) {
        controller.setRemotePlayerChatBubble(slot, text);
    }

    private void onRemoteTraffic(int count, Float32Array data) {
        int clamped = Math.max(0, Math.min(MAX_SYNCED_TRAFFIC, count));
        int floats = clamped * Simulation.TRAFFIC_NET_STRIDE;
        if (data != null && floats > 0) {
            int copy = Math.min(floats, Math.min(data.getLength(), trafficRxJava.length));
            for (int i = 0; i < copy; i++) trafficRxJava[i] = data.get(i);
        }
        controller.applyRemoteTrafficSnapshot(clamped, trafficRxJava);
    }

    @JSFunctor interface EnterCallback extends JSObject { void run(int slot, boolean suppressTraffic, int mapId); }
    @JSFunctor interface VoidCallback extends JSObject { void run(); }
    @JSFunctor interface BoolCallback extends JSObject { void run(boolean value); }
    @JSFunctor interface MapChangeCallback extends JSObject { void run(int mapId, int slot); }
    @JSFunctor interface RemoteStateCallback extends JSObject {
        void run(int slot, String peerId, String name, Float32Array pkt);
    }
    @JSFunctor interface IntCallback extends JSObject { void run(int slot); }
    @JSFunctor interface BumpCallback extends JSObject { void run(float dvx, float dvz, float imp); }
    @JSFunctor interface DoubleCallback extends JSObject { void run(double sec); }
    @JSFunctor interface ChatCallback extends JSObject {
        void run(int slot, String name, String text, boolean isQuick);
    }
    @JSFunctor interface TrafficStateCallback extends JSObject {
        void run(int count, Float32Array data);
    }

    @JSBody(params = {"onEnter", "onLeave", "onTraffic", "onMapChange", "onRemote", "onRemoteLeft",
                      "onBump", "onWeather", "onTeleport", "onChat", "onTrafficState"},
            script = "if (window.__ivmMpBind) window.__ivmMpBind({"
                    + "onEnter: onEnter, onLeave: onLeave, onTraffic: onTraffic, onMapChange: onMapChange,"
                    + "onRemote: onRemote, onRemoteLeft: onRemoteLeft,"
                    + "onBump: onBump, onWeather: onWeather, onTeleport: onTeleport, onChat: onChat,"
                    + "onTrafficState: onTrafficState"
                    + "});")
    private static native void jsBind(EnterCallback onEnter,
                                      VoidCallback onLeave,
                                      BoolCallback onTraffic,
                                      MapChangeCallback onMapChange,
                                      RemoteStateCallback onRemote,
                                      IntCallback onRemoteLeft,
                                      BumpCallback onBump,
                                      DoubleCallback onWeather,
                                      IntCallback onTeleport,
                                      ChatCallback onChat,
                                      TrafficStateCallback onTrafficState);

    @JSBody(params = {"button"},
            script = "return Boolean(window.__ivmMpGamepadQuickChat && window.__ivmMpGamepadQuickChat(button));")
    private static native boolean jsHandleGamepadQuickChat(int button);

    @JSBody(script = "return Boolean(window.__ivmMpConnected && window.__ivmMpConnected());")
    private static native boolean jsIsConnected();

    @JSBody(script = "if (window.__ivmMpOpenModal) window.__ivmMpOpenModal();")
    private static native void jsOpenModal();

    @JSBody(script = "return window.__ivmMpStatusText ? String(window.__ivmMpStatusText()) : '';")
    private static native String jsStatusText();

    @JSBody(script = "return Boolean(window.__ivmMpIsHost && window.__ivmMpIsHost());")
    private static native boolean jsIsHost();

    @JSBody(script = "return window.__ivmMpPeerCount ? window.__ivmMpPeerCount() : 0;")
    private static native int jsPeerCount();

    @JSBody(params = {"pkt"},
            script = "if (window.__ivmMpSendState) window.__ivmMpSendState(pkt);")
    private static native void jsSendState(Float32Array pkt);

    @JSBody(params = {"count", "data"},
            script = "if (window.__ivmMpSendTraffic) window.__ivmMpSendTraffic(count, data);")
    private static native void jsSendTraffic(int count, Float32Array data);

    @JSBody(params = {"enabled"},
            script = "if (window.__ivmMpSetTrafficEnabled) window.__ivmMpSetTrafficEnabled(Boolean(enabled));")
    private static native void jsSetTrafficEnabled(boolean enabled);

    @JSBody(params = {"peerId", "dvx", "dvz", "imp"},
            script = "if (window.__ivmMpSendBump) window.__ivmMpSendBump(peerId, dvx, dvz, imp);")
    private static native void jsSendBump(String peerId, float dvx, float dvz, float imp);

    @JSBody(params = {"sec"},
            script = "if (window.__ivmMpSendWeather) window.__ivmMpSendWeather(sec);")
    private static native void jsSendWeather(double sec);

    @JSBody(params = {"mapId"},
            script = "if (window.__ivmMpSetMap) window.__ivmMpSetMap(mapId);")
    private static native void jsSetMap(int mapId);
}
