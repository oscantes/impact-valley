import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Offline GLB/glTF 2.0 (including EXT_meshopt_compression + KHR_mesh_quantization)
 * -> Impact Valley Flexbody (.ivmesh) processor & studio thumbnail renderer.
 */
public final class CarAssetTool {
    private static final int MAGIC = 0x314D5649; // "IVM1"

    static final int SEC_BODY_PAINT = 0;
    static final int SEC_TRIM = 1;
    static final int SEC_GLASS = 2;
    static final int SEC_HEADLIGHTS = 3;
    static final int SEC_BRAKELIGHTS = 4;
    static final int SEC_WHEEL = 5;
    static final int SEC_INTERIOR = 6;
    static final int SEC_STEERING_WHEEL = 7;
    static final int SECTION_COUNT = 8;

    static final byte REG_FIXED = -1;
    static final byte REG_HOOD = 0;
    static final byte REG_TRUNK = 1;
    static final byte REG_LEFT_DOOR = 2;
    static final byte REG_RIGHT_DOOR = 3;
    static final byte REG_FRONT_BUMPER = 4;
    static final byte REG_REAR_BUMPER = 5;

    static final class Tri {
        float x0, y0, z0, nx0, ny0, nz0;
        float x1, y1, z1, nx1, ny1, nz1;
        float x2, y2, z2, nx2, ny2, nz2;
        float r, g, b, a, gloss;
        int section;
        byte region;
        String meshName;
        String matName;

        Tri copy() {
            Tri t = new Tri();
            t.x0 = x0; t.y0 = y0; t.z0 = z0; t.nx0 = nx0; t.ny0 = ny0; t.nz0 = nz0;
            t.x1 = x1; t.y1 = y1; t.z1 = z1; t.nx1 = nx1; t.ny1 = ny1; t.nz1 = nz1;
            t.x2 = x2; t.y2 = y2; t.z2 = z2; t.nx2 = nx2; t.ny2 = ny2; t.nz2 = nz2;
            t.r = r; t.g = g; t.b = b; t.a = a; t.gloss = gloss;
            t.section = section; t.region = region; t.meshName = meshName; t.matName = matName;
            return t;
        }
    }

    static final class CarConfig {
        final String id;
        final float targetLength;
        final float yawDeg;
        final float pitchDeg;
        final int maxTris;
        final float paintR, paintG, paintB;
        final String[] dropMeshKeywords;
        final String[] dropMatKeywords;
        final String[] paintMatKeywords;
        final String[] glassMatKeywords;
        final String[] wheelKeywords;
        final String[] wheelAnchorExclude;
        final String[] headlightKeywords;
        final String[] taillightKeywords;
        final String[] interiorKeywords;
        final boolean autoDetectPaintByDominance;
        final boolean isPickupOrSuv;
        final boolean isLowCoupeOrSupercar;

        CarConfig(String id, float targetLength, float yawDeg, float pitchDeg,
                  int maxTris, int thumbPaintRgb,
                  String[] dropMeshKeywords, String[] dropMatKeywords,
                  String[] paintMatKeywords, String[] glassMatKeywords,
                  String[] wheelKeywords, String[] wheelAnchorExclude,
                  String[] headlightKeywords, String[] taillightKeywords,
                  String[] interiorKeywords,
                  boolean autoDetectPaintByDominance, boolean isPickupOrSuv, boolean isLowCoupeOrSupercar) {
            this.id = id;
            this.targetLength = targetLength;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.maxTris = maxTris;
            this.paintR = ((thumbPaintRgb >> 16) & 255) / 255f;
            this.paintG = ((thumbPaintRgb >> 8) & 255) / 255f;
            this.paintB = (thumbPaintRgb & 255) / 255f;
            this.dropMeshKeywords = dropMeshKeywords;
            this.dropMatKeywords = dropMatKeywords;
            this.paintMatKeywords = paintMatKeywords;
            this.glassMatKeywords = glassMatKeywords;
            this.wheelKeywords = wheelKeywords;
            this.wheelAnchorExclude = wheelAnchorExclude;
            this.headlightKeywords = headlightKeywords;
            this.taillightKeywords = taillightKeywords;
            this.interiorKeywords = interiorKeywords;
            this.autoDetectPaintByDominance = autoDetectPaintByDominance;
            this.isPickupOrSuv = isPickupOrSuv;
            this.isLowCoupeOrSupercar = isLowCoupeOrSupercar;
        }
    }

    private static final Map<String, CarConfig> CONFIGS = new LinkedHashMap<>();
    static {
        // 0: Valley 100 Sedan (Audi 100 C4 by Nieve5677, CC-BY 4.0)
        CONFIGS.put("audi100", new CarConfig(
                "audi100", 4.78f, 180f, 0f, 44000, 0x208E99,
                new String[]{"badge", "logo", "emblem", "plate", "shadow", "plane"},
                new String[]{"badge", "logo", "emblem", "plate"},
                new String[]{"palettematerial003"},
                new String[]{"palettematerial004", "palettematerial005", "glass", "window"},
                new String[]{"wheel", "tire", "tyre", "rim"},
                new String[]{"caliper", "brake", "disc"},
                new String[]{"headlight"},
                new String[]{"taillight", "tailight", "brake"},
                new String[]{"interior", "seat", "dash"},
                false, false, false));

        // 1: Ridgeline 4x4 (Lada Niva 4x4 SUV by Ivaskiv Grigory, CC-BY 4.0)
        CONFIGS.put("niva", new CarConfig(
                "niva", 4.18f, 180f, 0f, 25000, 0x3A6E4E,
                new String[]{"badge", "logo", "emblem", "plate", "shadow", "plane"},
                new String[]{"badge", "logo", "emblem", "plate"},
                new String[]{"nivamat"},
                new String[]{"glass", "window"},
                new String[]{"tiremat", "wheel", "tire", "tyre", "rim"},
                new String[]{"caliper", "brake", "disc"},
                new String[]{"headlight"},
                new String[]{"taillight", "tailight", "stop"},
                new String[]{"interior", "seat", "dash", "salon"},
                false, true, false));

        // 2: Vortex M4 Coupe (BMW M4 Competition by SRT Performance, CC-BY 4.0)
        CONFIGS.put("bmw_m4", new CarConfig(
                "bmw_m4", 4.76f, 180f, 0f, 48000, 0xB82934,
                new String[]{"logo", "emblem", "badge", "plate"},
                new String[]{"logo", "badge", "plate", "emblem", "engine51", "raidiator1"},
                new String[]{"white41", "zx1", "livery1", "body151", "paint", "carpaint"},
                new String[]{"glass", "window"},
                new String[]{"m8rim", "wheel", "tire", "tyre", "rim"},
                new String[]{"caliper", "brake", "disc"},
                new String[]{"headlight", "led11"},
                new String[]{"redlight", "taillight"},
                new String[]{"interior", "dash", "seat", "steer"},
                false, false, true));

        // 3: Stern 300 Classic (Mercedes-Benz 300D W123 by lazercar, CC-BY 4.0)
        CONFIGS.put("w123", new CarConfig(
                "w123", 4.74f, 180f, 0f, 45000, 0xC6963E,
                new String[]{"logo", "emblem", "star", "plate"},
                new String[]{"license_plate", "logo", "emblem"},
                new String[]{"body"},
                new String[]{"window", "glass"},
                new String[]{"tire", "wheel", "rim"},
                new String[]{"caliper", "brake", "disc"},
                new String[]{"headlight"},
                new String[]{"tailight", "taillight"},
                new String[]{"interior"},
                false, false, false));

        // 4: Koral 45 Hot Hatch (Yugo Koral 45 by Tomislav Tomljenovic, CC-BY 4.0)
        CONFIGS.put("yugo", new CarConfig(
                "yugo", 3.92f, 180f, 0f, 25000, 0xC9472B,
                new String[]{"logo", "emblem", "badge", "plate"},
                new String[]{"logo", "emblem", "badge", "plate"},
                new String[]{"karoserija", "body", "paint"},
                new String[]{"prozori", "glass", "window"},
                new String[]{"gume", "wheel", "tire", "tyre", "rim"},
                new String[]{"caliper", "brake", "disc"},
                new String[]{"headlight", "far"},
                new String[]{"taillight", "stop"},
                new String[]{"unutrasnjost", "interior", "seat", "dash"},
                false, false, false));

        // 5: Apex GT Supercar (Khronos Car Concept by DGG & Eric Chadwick, CC-BY 4.0)
        CONFIGS.put("carconcept", new CarConfig(
                "carconcept", 4.62f, 180f, 0f, 42000, 0x2462B8,
                new String[]{"license", "logo", "badge", "emblem", "khronos", "caliper", "brakedisc", "rotor", "brake", "engine", "pedal", "floormat"},
                new String[]{"license", "logo", "badge", "brake", "disc", "floormat", "hardware", "mechanical"},
                new String[]{"paint 1", "paint 2", "panel sides"},
                new String[]{"glass", "windshield"},
                new String[]{"rim1", "rim2", "wheel", "tire", "rim", "mat_2"},
                new String[]{"caliper", "brake", "disc", "hub"},
                new String[]{"headlight", "frontlight", "lamp_f"},
                new String[]{"taillight", "rearlight", "brakelight"},
                new String[]{"interior", "dash", "seat", "cage"},
                false, false, true));

        // Bonus candidate: Retro 965 Classic (Car Scene by toivo, CC-BY 4.0)
        CONFIGS.put("swastyy", new CarConfig(
                "swastyy", 3.96f, 180f, 0f, 13000, 0xC95B3C,
                new String[]{"chest", "shadow", "lantern", "logo", "number_plate", "wheel_004", "wheel_005"},
                new String[]{"chest", "shadow", "lantern", "number"},
                new String[]{"body"},
                new String[]{"glass"},
                new String[]{"wheel_00", "wheel_01", "wheel_02", "wheel_03", "wheels"},
                new String[]{"caliper", "brake"},
                new String[]{"lights_00", "lights_01"},
                new String[]{"lights_02", "lights_03", "lights_04", "lights_05"},
                new String[]{"interior"},
                false, false, false));

        // Bonus candidate: Volga 2107 Rally (Lada 2107 by Aslan, CC-BY 4.0)
        CONFIGS.put("lada2107", new CarConfig(
                "lada2107", 4.30f, 180f, 0f, 12000, 0xB8C4CF,
                new String[]{"logo", "emblem", "plate"},
                new String[]{"logo_lock", "logo", "plate"},
                new String[]{"palettematerial001", "body", "paint", "material.039"},
                new String[]{"glass", "f_glass", "rear_glass", "window"},
                new String[]{"kama", "wheel", "tire"},
                new String[]{"caliper", "brake"},
                new String[]{"f_turn", "headlight"},
                new String[]{"tail", "rear_light"},
                new String[]{"interior", "door_plating"},
                true, false, false));
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: inspect <file> | convert <configId> <input> <outIvmesh> <outThumbPng> [yawOverrideDeg] | upgrade-wheels <modelsDir>");
            System.exit(1);
        }
        if ("inspect".equals(args[0])) {
            inspectModel(Paths.get(args[1]));
        } else if ("inspect-cockpit".equals(args[0])) {
            CarConfig cfg = CONFIGS.get(args[1]);
            if (cfg == null) throw new IllegalArgumentException("Unknown config: " + args[1]);
            inspectCockpit(cfg, Paths.get(args[2]));
        } else if ("preview-wheels".equals(args[0])) {
            previewSteeringWheels(Paths.get(args[1]), Paths.get(args[2]));
        } else if ("patch-steering-wheels".equals(args[0])) {
            patchIvMeshSteeringWheels(Paths.get(args[1]), Paths.get(args[2]));
        } else if ("rebuild-all".equals(args[0])) {
            rebuildAllCars(Paths.get(args[1]), Paths.get(args[2]), Paths.get(args[3]));
        } else if ("upgrade-wheels".equals(args[0])) {
            upgradeIvMeshWheels(Paths.get(args[1]));
        } else if ("convert".equals(args[0])) {
            CarConfig cfg = CONFIGS.get(args[1]);
            if (cfg == null) throw new IllegalArgumentException("Unknown config: " + args[1]);
            float yaw = args.length >= 6 ? Float.parseFloat(args[5]) : cfg.yawDeg;
            Path glbDir = Paths.get(args[2]).toAbsolutePath().getParent();
            convertModel(cfg, Paths.get(args[2]), Paths.get(args[3]), Paths.get(args[4]), yaw, glbDir);
        }
    }

    // =========================================================================
    // GLB / glTF 2.0 + EXT_meshopt_compression Loader
    // =========================================================================

    static final class GltfData {
        Map<String, Object> root;
        byte[] binChunk;
        Path baseDir;
        Map<Integer, BufferedImage> imageCache = new HashMap<>();
        Map<Integer, byte[]> decodedBvCache = new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static GltfData loadGltf(Path path) throws Exception {
        GltfData data = new GltfData();
        data.baseDir = path.toAbsolutePath().getParent();
        byte[] all = Files.readAllBytes(path);
        if (all.length >= 20 && all[0] == 'g' && all[1] == 'l' && all[2] == 'T' && all[3] == 'F') {
            ByteBuffer bb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            int pos = 12;
            String jsonStr = null;
            while (pos + 8 <= all.length) {
                int chunkLen = bb.getInt(pos);
                int chunkType = bb.getInt(pos + 4);
                pos += 8;
                if (chunkType == 0x4E4F534A) jsonStr = new String(all, pos, chunkLen, StandardCharsets.UTF_8);
                else if (chunkType == 0x004E4942) data.binChunk = Arrays.copyOfRange(all, pos, Math.min(all.length, pos + chunkLen));
                pos += chunkLen;
            }
            if (jsonStr == null) throw new IOException("No JSON chunk in GLB");
            data.root = (Map<String, Object>) JsonParser.parse(jsonStr);
        } else {
            data.root = (Map<String, Object>) JsonParser.parse(new String(all, StandardCharsets.UTF_8));
            List<Object> buffers = list(data.root, "buffers");
            if (buffers != null && !buffers.isEmpty()) {
                String uri = str(map(buffers.get(0)), "uri");
                if (uri != null) {
                    if (uri.startsWith("data:")) data.binChunk = Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1));
                    else data.binChunk = Files.readAllBytes(data.baseDir.resolve(uri));
                }
            }
        }
        return data;
    }

    private static byte[] getBufferViewBytes(GltfData g, int bvIdx) {
        byte[] cached = g.decodedBvCache.get(bvIdx);
        if (cached != null) return cached;
        List<Object> bvs = list(g.root, "bufferViews");
        Map<String, Object> bv = map(bvs.get(bvIdx));
        Map<String, Object> exts = map(bv.get("extensions"));
        Map<String, Object> mopt = exts == null ? null : map(exts.get("EXT_meshopt_compression"));
        byte[] out;
        if (mopt != null) {
            int srcOff = mopt.containsKey("byteOffset") ? numInt(mopt.get("byteOffset")) : 0;
            int srcLen = numInt(mopt.get("byteLength"));
            int stride = numInt(mopt.get("byteStride"));
            int count = numInt(mopt.get("count"));
            String mode = str(mopt, "mode");
            String filter = str(mopt, "filter");
            out = new byte[count * stride];
            if ("TRIANGLES".equals(mode)) {
                int rc = MeshoptDecoder.decodeIndexBuffer(out, count, stride, g.binChunk, srcOff, srcLen);
                if (rc != 0) throw new RuntimeException("Meshopt index decode failed: " + rc + " bv=" + bvIdx);
            } else if ("ATTRIBUTES".equals(mode)) {
                int rc = MeshoptDecoder.decodeVertexBuffer(out, count, stride, g.binChunk, srcOff, srcLen);
                if (rc != 0) throw new RuntimeException("Meshopt vertex decode failed: " + rc + " bv=" + bvIdx);
                if ("OCTAHEDRAL".equals(filter)) {
                    MeshoptDecoder.decodeFilterOct(out, count, stride);
                } else if ("QUATERNION".equals(filter)) {
                    // unused for static car meshes
                } else if ("EXPONENTIAL".equals(filter)) {
                    // unused
                }
            } else {
                // INDICES mode fallback
                int rc = MeshoptDecoder.decodeIndexSequence(out, count, stride, g.binChunk, srcOff, srcLen);
                if (rc != 0) throw new RuntimeException("Meshopt seq decode failed: " + rc);
            }
        } else {
            int offset = bv.containsKey("byteOffset") ? numInt(bv.get("byteOffset")) : 0;
            int len = numInt(bv.get("byteLength"));
            out = Arrays.copyOfRange(g.binChunk, offset, Math.min(g.binChunk.length, offset + len));
        }
        g.decodedBvCache.put(bvIdx, out);
        return out;
    }

    private static BufferedImage loadGltfImage(GltfData g, int imageIndex) {
        if (g.imageCache.containsKey(imageIndex)) return g.imageCache.get(imageIndex);
        BufferedImage img = null;
        try {
            List<Object> images = list(g.root, "images");
            if (images != null && imageIndex >= 0 && imageIndex < images.size()) {
                Map<String, Object> im = map(images.get(imageIndex));
                String uri = str(im, "uri");
                if (uri != null && !uri.isEmpty()) {
                    if (uri.startsWith("data:")) {
                        byte[] raw = Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1));
                        img = ImageIO.read(new ByteArrayInputStream(raw));
                    } else {
                        Path p = g.baseDir.resolve(uri);
                        if (Files.exists(p)) img = ImageIO.read(p.toFile());
                    }
                } else if (im.containsKey("bufferView")) {
                    byte[] raw = getBufferViewBytes(g, numInt(im.get("bufferView")));
                    img = ImageIO.read(new ByteArrayInputStream(raw));
                }
            }
        } catch (Exception ignored) {}
        g.imageCache.put(imageIndex, img);
        return img;
    }

    private static float[] readAccessorFloats(GltfData g, int accIdx) {
        List<Object> accs = list(g.root, "accessors");
        List<Object> bvs = list(g.root, "bufferViews");
        Map<String, Object> acc = map(accs.get(accIdx));
        int count = numInt(acc.get("count"));
        String type = str(acc, "type");
        int compCount = switch (type) {
            case "SCALAR" -> 1;
            case "VEC2" -> 2;
            case "VEC3" -> 3;
            case "VEC4" -> 4;
            default -> 1;
        };
        int compType = numInt(acc.get("componentType"));
        boolean normalized = Boolean.TRUE.equals(acc.get("normalized"));
        float[] out = new float[count * compCount];
        if (!acc.containsKey("bufferView")) return out;
        int bvIdx = numInt(acc.get("bufferView"));
        Map<String, Object> bv = map(bvs.get(bvIdx));
        byte[] bytes = getBufferViewBytes(g, bvIdx);
        int accOff = acc.containsKey("byteOffset") ? numInt(acc.get("byteOffset")) : 0;
        int compBytes = switch (compType) {
            case 5120, 5121 -> 1;
            case 5122, 5123 -> 2;
            case 5125, 5126 -> 4;
            default -> 4;
        };
        int stride = bv.containsKey("byteStride") ? numInt(bv.get("byteStride")) : compBytes * compCount;
        // Also check meshopt stride if bv.byteStride wasn't set
        if (!bv.containsKey("byteStride")) {
            Map<String, Object> exts = map(bv.get("extensions"));
            Map<String, Object> mopt = exts == null ? null : map(exts.get("EXT_meshopt_compression"));
            if (mopt != null && mopt.containsKey("byteStride")) stride = numInt(mopt.get("byteStride"));
        }
        ByteBuffer bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            int base = accOff + i * stride;
            for (int c = 0; c < compCount; c++) {
                int p = base + c * compBytes;
                if (p + compBytes > bytes.length) continue;
                float val;
                if (compType == 5126) val = bb.getFloat(p);
                else if (compType == 5121) { int u = bb.get(p) & 0xFF; val = normalized ? u / 255f : u; }
                else if (compType == 5123) { int u = bb.getShort(p) & 0xFFFF; val = normalized ? u / 65535f : u; }
                else if (compType == 5122) { short s = bb.getShort(p); val = normalized ? Math.max(-1f, s / 32767f) : s; }
                else if (compType == 5120) { byte s = bb.get(p); val = normalized ? Math.max(-1f, s / 127f) : s; }
                else if (compType == 5125) { val = (float) (bb.getInt(p) & 0xFFFFFFFFL); }
                else val = 0f;
                out[i * compCount + c] = val;
            }
        }
        return out;
    }

    private static int[] readAccessorInts(GltfData g, int accIdx) {
        List<Object> accs = list(g.root, "accessors");
        List<Object> bvs = list(g.root, "bufferViews");
        Map<String, Object> acc = map(accs.get(accIdx));
        int count = numInt(acc.get("count"));
        int compType = numInt(acc.get("componentType"));
        int[] out = new int[count];
        if (!acc.containsKey("bufferView")) return out;
        int bvIdx = numInt(acc.get("bufferView"));
        Map<String, Object> bv = map(bvs.get(bvIdx));
        byte[] bytes = getBufferViewBytes(g, bvIdx);
        int accOff = acc.containsKey("byteOffset") ? numInt(acc.get("byteOffset")) : 0;
        int compBytes = compType == 5121 ? 1 : compType == 5123 ? 2 : 4;
        int stride = bv.containsKey("byteStride") ? numInt(bv.get("byteStride")) : compBytes;
        ByteBuffer bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            int p = accOff + i * stride;
            if (p + compBytes > bytes.length) continue;
            if (compType == 5121) out[i] = bb.get(p) & 0xFF;
            else if (compType == 5123) out[i] = bb.getShort(p) & 0xFFFF;
            else out[i] = bb.getInt(p);
        }
        return out;
    }

    private static List<Tri> extractAllTriangles(GltfData g, CarConfig cfg) {
        List<Tri> tris = new ArrayList<>();
        List<Object> scenes = list(g.root, "scenes");
        List<Object> nodes = list(g.root, "nodes");
        if (nodes == null) return tris;
        int sceneIdx = g.root.containsKey("scene") ? numInt(g.root.get("scene")) : 0;
        List<Integer> roots = new ArrayList<>();
        if (scenes != null && sceneIdx < scenes.size()) {
            List<Object> rns = list(map(scenes.get(sceneIdx)), "nodes");
            if (rns != null) for (Object o : rns) roots.add(numInt(o));
        } else {
            for (int i = 0; i < nodes.size(); i++) roots.add(i);
        }
        float[] ident = identity4();
        for (int rootIdx : roots) traverseNode(g, cfg, rootIdx, ident, "", tris);
        return tris;
    }

    private static void traverseNode(GltfData g, CarConfig cfg, int nodeIdx, float[] parentMat,
                                     String parentPath, List<Tri> out) {
        List<Object> nodes = list(g.root, "nodes");
        Map<String, Object> node = map(nodes.get(nodeIdx));
        String nName = str(node, "name");
        String path = parentPath.isEmpty() ? (nName == null ? "" : nName) : (nName == null ? parentPath : parentPath + "/" + nName);
        float[] world = mul4(parentMat, nodeMatrix(node));
        if (node.containsKey("mesh")) extractMesh(g, cfg, numInt(node.get("mesh")), world, path, out);
        List<Object> children = list(node, "children");
        if (children != null) for (Object c : children) traverseNode(g, cfg, numInt(c), world, path, out);
    }

    private static void extractMesh(GltfData g, CarConfig cfg, int meshIdx, float[] worldMat,
                                    String nodePath, List<Tri> out) {
        List<Object> meshes = list(g.root, "meshes");
        List<Object> materials = list(g.root, "materials");
        List<Object> textures = list(g.root, "textures");
        Map<String, Object> mesh = map(meshes.get(meshIdx));
        String meshName = str(mesh, "name");
        String fullMeshName = (meshName != null ? meshName : "") + " " + nodePath;
        String lowerMesh = fullMeshName.toLowerCase(Locale.ROOT);
        if (cfg != null && matchesAny(lowerMesh, cfg.dropMeshKeywords)) return;

        float[] normalMat = normalMatrix3(worldMat);
        boolean flipWinding = det3(worldMat) < 0f;

        List<Object> prims = list(mesh, "primitives");
        if (prims == null) return;
        for (Object po : prims) {
            Map<String, Object> prim = map(po);
            int mode = prim.containsKey("mode") ? numInt(prim.get("mode")) : 4;
            if (mode != 4) continue;

            String matName = "";
            float mr = 0.78f, mg = 0.78f, mb = 0.80f, ma = 1.0f;
            float roughness = 0.45f, metallic = 0.1f;
            BufferedImage baseTex = null;
            boolean isEmissive = false;
            boolean isBlend = false;

            if (prim.containsKey("material") && materials != null) {
                int mIdx = numInt(prim.get("material"));
                if (mIdx >= 0 && mIdx < materials.size()) {
                    Map<String, Object> mat = map(materials.get(mIdx));
                    matName = str(mat, "name") != null ? str(mat, "name") : ("mat_" + mIdx);
                    if (cfg != null && matchesAny(matName.toLowerCase(Locale.ROOT), cfg.dropMatKeywords)) continue;
                    if ("BLEND".equals(str(mat, "alphaMode"))) isBlend = true;
                    Map<String, Object> pbr = map(mat.get("pbrMetallicRoughness"));
                    if (pbr != null) {
                        List<Object> bcf = list(pbr, "baseColorFactor");
                        if (bcf != null && bcf.size() >= 4) {
                            mr = numFloat(bcf.get(0)); mg = numFloat(bcf.get(1));
                            mb = numFloat(bcf.get(2)); ma = numFloat(bcf.get(3));
                        }
                        if (pbr.containsKey("roughnessFactor")) roughness = numFloat(pbr.get("roughnessFactor"));
                        if (pbr.containsKey("metallicFactor")) metallic = numFloat(pbr.get("metallicFactor"));
                        Map<String, Object> bct = map(pbr.get("baseColorTexture"));
                        if (bct != null && bct.containsKey("index") && textures != null) {
                            int tIdx = numInt(bct.get("index"));
                            if (tIdx >= 0 && tIdx < textures.size()) {
                                Map<String, Object> tex = map(textures.get(tIdx));
                                if (tex.containsKey("source")) baseTex = loadGltfImage(g, numInt(tex.get("source")));
                            }
                        }
                    }
                    // Also handle KHR_materials_pbrSpecularGlossiness (used by w123.glb)
                    Map<String, Object> matExts = map(mat.get("extensions"));
                    if (matExts != null && matExts.containsKey("KHR_materials_pbrSpecularGlossiness")) {
                        Map<String, Object> sg = map(matExts.get("KHR_materials_pbrSpecularGlossiness"));
                        List<Object> df = list(sg, "diffuseFactor");
                        if (df != null && df.size() >= 4) {
                            mr = numFloat(df.get(0)); mg = numFloat(df.get(1));
                            mb = numFloat(df.get(2)); ma = numFloat(df.get(3));
                        }
                        if (sg.containsKey("glossinessFactor")) roughness = 1f - numFloat(sg.get("glossinessFactor"));
                    }
                    List<Object> ef = list(mat, "emissiveFactor");
                    if (ef != null && ef.size() >= 3) {
                        float er = numFloat(ef.get(0)), eg = numFloat(ef.get(1)), eb = numFloat(ef.get(2));
                        if (er + eg + eb > 0.35f) {
                            isEmissive = true;
                            if (mr + mg + mb < 0.25f) { mr = Math.min(1f, er); mg = Math.min(1f, eg); mb = Math.min(1f, eb); }
                        }
                    }
                }
            }

            Map<String, Object> attrs = map(prim.get("attributes"));
            if (attrs == null || !attrs.containsKey("POSITION")) continue;
            float[] pos = readAccessorFloats(g, numInt(attrs.get("POSITION")));
            float[] nrm = attrs.containsKey("NORMAL") ? readAccessorFloats(g, numInt(attrs.get("NORMAL"))) : null;
            float[] uv = attrs.containsKey("TEXCOORD_0") ? readAccessorFloats(g, numInt(attrs.get("TEXCOORD_0"))) : null;
            float[] col = attrs.containsKey("COLOR_0") ? readAccessorFloats(g, numInt(attrs.get("COLOR_0"))) : null;
            int colComp = col != null && pos.length > 0 ? col.length / (pos.length / 3) : 0;

            int[] idx;
            if (prim.containsKey("indices")) idx = readAccessorInts(g, numInt(prim.get("indices")));
            else {
                int vc = pos.length / 3;
                idx = new int[vc];
                for (int i = 0; i < vc; i++) idx[i] = i;
            }

            float gloss = Math.max(0.08f, Math.min(0.96f, 1f - roughness * 0.85f + metallic * 0.15f));
            if (isEmissive) gloss = 2.0f;

            for (int t = 0; t + 2 < idx.length; t += 3) {
                int i0 = idx[t], i1 = flipWinding ? idx[t + 2] : idx[t + 1], i2 = flipWinding ? idx[t + 1] : idx[t + 2];
                if (i0 < 0 || i1 < 0 || i2 < 0) continue;
                if (i0 * 3 + 2 >= pos.length || i1 * 3 + 2 >= pos.length || i2 * 3 + 2 >= pos.length) continue;

                Tri tri = new Tri();
                float[] p0 = mulPoint(worldMat, pos[i0 * 3], pos[i0 * 3 + 1], pos[i0 * 3 + 2]);
                float[] p1 = mulPoint(worldMat, pos[i1 * 3], pos[i1 * 3 + 1], pos[i1 * 3 + 2]);
                float[] p2 = mulPoint(worldMat, pos[i2 * 3], pos[i2 * 3 + 1], pos[i2 * 3 + 2]);
                tri.x0 = p0[0]; tri.y0 = p0[1]; tri.z0 = p0[2];
                tri.x1 = p1[0]; tri.y1 = p1[1]; tri.z1 = p1[2];
                tri.x2 = p2[0]; tri.y2 = p2[1]; tri.z2 = p2[2];

                float ax = tri.x1 - tri.x0, ay = tri.y1 - tri.y0, az = tri.z1 - tri.z0;
                float bx = tri.x2 - tri.x0, by = tri.y2 - tri.y0, bz = tri.z2 - tri.z0;
                float fnx = ay * bz - az * by, fny = az * bx - ax * bz, fnz = ax * by - ay * bx;
                float area2 = (float) Math.sqrt(fnx * fnx + fny * fny + fnz * fnz);
                if (area2 < 1e-8f) continue;
                fnx /= area2; fny /= area2; fnz /= area2;

                if (nrm != null && i0 * 3 + 2 < nrm.length && i1 * 3 + 2 < nrm.length && i2 * 3 + 2 < nrm.length) {
                    float[] nn0 = mulNormal(normalMat, nrm[i0 * 3], nrm[i0 * 3 + 1], nrm[i0 * 3 + 2]);
                    float[] nn1 = mulNormal(normalMat, nrm[i1 * 3], nrm[i1 * 3 + 1], nrm[i1 * 3 + 2]);
                    float[] nn2 = mulNormal(normalMat, nrm[i2 * 3], nrm[i2 * 3 + 1], nrm[i2 * 3 + 2]);
                    tri.nx0 = nn0[0]; tri.ny0 = nn0[1]; tri.nz0 = nn0[2];
                    tri.nx1 = nn1[0]; tri.ny1 = nn1[1]; tri.nz1 = nn1[2];
                    tri.nx2 = nn2[0]; tri.ny2 = nn2[1]; tri.nz2 = nn2[2];
                } else {
                    tri.nx0 = tri.nx1 = tri.nx2 = fnx;
                    tri.ny0 = tri.ny1 = tri.ny2 = fny;
                    tri.nz0 = tri.nz1 = tri.nz2 = fnz;
                }

                float tr = mr, tg = mg, tb = mb, ta = isBlend ? Math.min(ma, 0.55f) : ma;
                if (baseTex != null && uv != null && i0 * 2 + 1 < uv.length && i1 * 2 + 1 < uv.length && i2 * 2 + 1 < uv.length) {
                    float cu = (uv[i0 * 2] + uv[i1 * 2] + uv[i2 * 2]) / 3f;
                    float cv = (uv[i0 * 2 + 1] + uv[i1 * 2 + 1] + uv[i2 * 2 + 1]) / 3f;
                    float[] sc = sampleImage(baseTex, cu, cv);
                    tr *= sc[0]; tg *= sc[1]; tb *= sc[2]; ta *= sc[3];
                } else if (col != null && colComp >= 3 && i2 * colComp + 2 < col.length) {
                    float cr = (col[i0 * colComp] + col[i1 * colComp] + col[i2 * colComp]) / 3f;
                    float cg = (col[i0 * colComp + 1] + col[i1 * colComp + 1] + col[i2 * colComp + 1]) / 3f;
                    float cb = (col[i0 * colComp + 2] + col[i1 * colComp + 2] + col[i2 * colComp + 2]) / 3f;
                    tr *= cr; tg *= cg; tb *= cb;
                }
                tri.r = clamp01(tr); tri.g = clamp01(tg); tri.b = clamp01(tb); tri.a = clamp01(ta);
                tri.gloss = gloss;
                tri.meshName = fullMeshName;
                tri.matName = matName;
                out.add(tri);
            }
        }
    }

    private static float[] sampleImage(BufferedImage img, float u, float v) {
        int w = img.getWidth(), h = img.getHeight();
        float uu = u - (float) Math.floor(u);
        float vv = v - (float) Math.floor(v);
        int x = Math.max(0, Math.min(w - 1, (int) (uu * w)));
        int y = Math.max(0, Math.min(h - 1, (int) (vv * h)));
        int argb = img.getRGB(x, y);
        return new float[]{
                ((argb >> 16) & 255) / 255f,
                ((argb >> 8) & 255) / 255f,
                (argb & 255) / 255f,
                ((argb >>> 24) & 255) / 255f
        };
    }

    // =========================================================================
    // Inspect Command
    // =========================================================================

    private static void inspectModel(Path input) throws Exception {
        GltfData g = loadGltf(input);
        List<Tri> tris = extractAllTriangles(g, null);
        float[] bb = bounds(tris);
        Map<String, Integer> byMat = new LinkedHashMap<>();
        for (Tri t : tris) byMat.merge(t.matName, 1, Integer::sum);
        System.out.printf("FILE: %s  tris=%d  W=%.3f H=%.3f L=%.3f%n",
                input.getFileName(), tris.size(), bb[1]-bb[0], bb[3]-bb[2], bb[5]-bb[4]);
        byMat.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(15)
                .forEach(e -> System.out.printf("    %-32s : %d tris%n", e.getKey(), e.getValue()));
    }

    private static void inspectCockpit(CarConfig cfg, Path input) throws Exception {
        GltfData g = loadGltf(input);
        List<Tri> raw = extractAllTriangles(g, null);
        float radY = (float) Math.toRadians(cfg.yawDeg);
        float radX = (float) Math.toRadians(cfg.pitchDeg);
        float cy = (float) Math.cos(radY), sy = (float) Math.sin(radY);
        float cx = (float) Math.cos(radX), sx = (float) Math.sin(radX);
        for (Tri t : raw) rotateTri(t, cx, sx, cy, sy);
        float[] bb = bounds(raw);
        float spanX = bb[1] - bb[0], spanZ = bb[5] - bb[4];
        if (spanX > spanZ * 1.15f) {
            for (Tri t : raw) rotateTri(t, 1f, 0f, 0f, 1f);
            bb = bounds(raw);
            spanZ = bb[5] - bb[4];
        }
        float scale = cfg.targetLength / Math.max(0.01f, spanZ);
        float midX = (bb[0] + bb[1]) * 0.5f, minY = bb[2], midZ = (bb[4] + bb[5]) * 0.5f;
        for (Tri t : raw) {
            t.x0 = (t.x0 - midX) * scale; t.y0 = (t.y0 - minY) * scale; t.z0 = (t.z0 - midZ) * scale;
            t.x1 = (t.x1 - midX) * scale; t.y1 = (t.y1 - minY) * scale; t.z1 = (t.z1 - midZ) * scale;
            t.x2 = (t.x2 - midX) * scale; t.y2 = (t.y2 - minY) * scale; t.z2 = (t.z2 - midZ) * scale;
        }
        System.out.printf("=== COCKPIT [%s] raw=%d ===%n", cfg.id, raw.size());
        if ("bmw_m4".equals(cfg.id)) {
            int inSph = 0;
            Map<String, Integer> bm = new LinkedHashMap<>();
            List<Tri> sph = new ArrayList<>();
            for (Tri t : raw) {
                float cxT = (t.x0 + t.x1 + t.x2) / 3f;
                float cyT = (t.y0 + t.y1 + t.y2) / 3f;
                float czT = (t.z0 + t.z1 + t.z2) / 3f;
                double d = Math.sqrt((cxT + 0.372f)*(cxT + 0.372f) + (cyT - 0.88f)*(cyT - 0.88f) + (czT + 0.36f)*(czT + 0.36f));
                if (d < 0.24) { inSph++; bm.merge(t.matName, 1, Integer::sum); sph.add(t); }
            }
            float[] sb = sph.isEmpty() ? new float[6] : bounds(sph);
            System.out.printf("  bmw_m4 sphere(r=0.24): %d tris  X=[%.3f..%.3f] Y=[%.3f..%.3f] Z=[%.3f..%.3f]  mats=%s%n",
                    inSph, sb[0], sb[1], sb[2], sb[3], sb[4], sb[5], bm);
        }
        List<Tri> zone = new ArrayList<>();
        for (Tri t : raw) {
            float cxT = (t.x0 + t.x1 + t.x2) / 3f;
            float cyT = (t.y0 + t.y1 + t.y2) / 3f;
            float czT = (t.z0 + t.z1 + t.z2) / 3f;
            String lm = (t.meshName + " " + t.matName).toLowerCase(Locale.ROOT);
            if (lm.contains("window") || lm.contains("glass") || lm.contains("prozori") || lm.contains("palettematerial004") || lm.contains("palettematerial005")) continue;
            if ("carconcept".equals(cfg.id)) {
                if (lm.contains("steeringwheel")) zone.add(t);
            } else if (cxT > -0.62f && cxT < -0.10f && cyT > 0.65f && cyT < 1.24f && czT > -0.66f && czT < -0.18f) {
                zone.add(t);
            }
        }
        // Connected components by welded vertex position (5mm grid)
        int n = zone.size();
        int[] par = new int[n];
        for (int i = 0; i < n; i++) par[i] = i;
        Map<Long, Integer> vmap = new HashMap<>();
        for (int i = 0; i < n; i++) {
            Tri t = zone.get(i);
            long[] ks = {
                vKey(t.x0, t.y0, t.z0, 200f),
                vKey(t.x1, t.y1, t.z1, 200f),
                vKey(t.x2, t.y2, t.z2, 200f)
            };
            for (long k : ks) {
                Integer prev = vmap.putIfAbsent(k, i);
                if (prev != null) {
                    int a = i, b = prev;
                    while (par[a] != a) a = par[a] = par[par[a]];
                    while (par[b] != b) b = par[b] = par[par[b]];
                    if (a != b) par[a] = b;
                }
            }
        }
        Map<Integer, List<Tri>> comps = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            int r = i;
            while (par[r] != r) r = par[r] = par[par[r]];
            comps.computeIfAbsent(r, k -> new ArrayList<>()).add(zone.get(i));
        }
        comps.values().stream().sorted((a, b) -> b.size() - a.size()).limit(10).forEach(c -> {
            float[] b2 = bounds(c);
            System.out.printf("  comp %5d tris  X=[%.3f..%.3f](%.2f) Y=[%.3f..%.3f](%.2f) Z=[%.3f..%.3f](%.2f)  sample=%s|%s%n",
                    c.size(), b2[0], b2[1], b2[1]-b2[0], b2[2], b2[3], b2[3]-b2[2], b2[4], b2[5], b2[5]-b2[4],
                    c.get(0).meshName, c.get(0).matName);
        });
    }

    private static long vKey(float x, float y, float z, float inv) {
        long ix = Math.round(x * inv) + 100000L;
        long iy = Math.round(y * inv) + 100000L;
        long iz = Math.round(z * inv) + 100000L;
        return (ix << 40) ^ (iy << 20) ^ iz;
    }

    // =========================================================================
    // Real 3D Steering Wheel Extraction (from CC-BY 4.0 GLB source models)
    // =========================================================================

    private static List<Tri> loadNormalizedGlb(CarConfig cfg, Path glbFile, boolean applyDrops) throws Exception {
        GltfData g = loadGltf(glbFile);
        List<Tri> raw = extractAllTriangles(g, applyDrops ? cfg : null);
        float radY = (float) Math.toRadians(cfg.yawDeg);
        float radX = (float) Math.toRadians(cfg.pitchDeg);
        float cy = (float) Math.cos(radY), sy = (float) Math.sin(radY);
        float cx = (float) Math.cos(radX), sx = (float) Math.sin(radX);
        for (Tri t : raw) rotateTri(t, cx, sx, cy, sy);
        float[] bb = bounds(raw);
        float spanX = bb[1] - bb[0], spanZ = bb[5] - bb[4];
        if (spanX > spanZ * 1.15f) {
            for (Tri t : raw) rotateTri(t, 1f, 0f, 0f, 1f);
            bb = bounds(raw);
            spanZ = bb[5] - bb[4];
        }
        float scale = cfg.targetLength / Math.max(0.01f, spanZ);
        float midX = (bb[0] + bb[1]) * 0.5f, minY = bb[2], midZ = (bb[4] + bb[5]) * 0.5f;
        for (Tri t : raw) {
            t.x0 = (t.x0 - midX) * scale; t.y0 = (t.y0 - minY) * scale; t.z0 = (t.z0 - midZ) * scale;
            t.x1 = (t.x1 - midX) * scale; t.y1 = (t.y1 - minY) * scale; t.z1 = (t.z1 - midZ) * scale;
            t.x2 = (t.x2 - midX) * scale; t.y2 = (t.y2 - minY) * scale; t.z2 = (t.z2 - midZ) * scale;
        }
        return raw;
    }

    private static List<Tri> largestConnectedComponent(List<Tri> tris) {
        int n = tris.size();
        if (n == 0) return tris;
        int[] par = new int[n];
        for (int i = 0; i < n; i++) par[i] = i;
        Map<Long, Integer> vmap = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            Tri t = tris.get(i);
            long[] ks = {
                vKey(t.x0, t.y0, t.z0, 200f),
                vKey(t.x1, t.y1, t.z1, 200f),
                vKey(t.x2, t.y2, t.z2, 200f)
            };
            for (long k : ks) {
                Integer prev = vmap.putIfAbsent(k, i);
                if (prev != null) {
                    int a = i, b = prev;
                    while (par[a] != a) a = par[a] = par[par[a]];
                    while (par[b] != b) b = par[b] = par[par[b]];
                    if (a != b) par[a] = b;
                }
            }
        }
        Map<Integer, List<Tri>> comps = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            int r = i;
            while (par[r] != r) r = par[r] = par[par[r]];
            comps.computeIfAbsent(r, k -> new ArrayList<>()).add(tris.get(i));
        }
        return comps.values().stream().max(Comparator.comparingInt(List::size)).orElse(tris);
    }

    private static List<Tri> extractRealSteeringWheel(CarConfig cfg, Path glbDir) throws Exception {
        if (glbDir == null) return new ArrayList<>();
        String donorId;
        String donorFile;
        float targetRadius;
        if ("carconcept".equals(cfg.id)) {
            donorId = "carconcept";
            donorFile = "carconcept.glb";
            targetRadius = 0.174f;
        } else if ("bmw_m4".equals(cfg.id)) {
            donorId = "bmw_m4";
            donorFile = "bmw_m4_full.glb";
            targetRadius = 0.176f;
        } else if ("audi100".equals(cfg.id) || "w123".equals(cfg.id)) {
            donorId = "audi100";
            donorFile = "audi100.glb";
            targetRadius = "w123".equals(cfg.id) ? 0.184f : 0.176f;
        } else {
            donorId = "yugo";
            donorFile = "yugo.glb";
            targetRadius = "niva".equals(cfg.id) ? 0.180f : 0.174f;
        }
        Path donorPath = glbDir.resolve(donorFile);
        if (!Files.exists(donorPath)) {
            System.out.println("  [SteeringWheel] Donor GLB not found: " + donorPath);
            return new ArrayList<>();
        }
        CarConfig donorCfg = CONFIGS.get(donorId);
        List<Tri> raw = loadNormalizedGlb(donorCfg, donorPath, false);
        List<Tri> sw = new ArrayList<>();

        if ("carconcept".equals(donorId)) {
            for (Tri t : raw) {
                String lm = t.meshName.toLowerCase(Locale.ROOT);
                float czT = (t.z0 + t.z1 + t.z2) / 3f;
                if (lm.contains("steeringwheel")) {
                    sw.add(t.copy());
                } else if (lm.contains("steeringcylinder") && czT > -0.805f) {
                    // Sculpted central hub boss connecting the 4 aluminum spoke bars
                    sw.add(t.copy());
                }
            }
        } else if ("bmw_m4".equals(donorId)) {
            // Native 3,594-tri BMW M4 Competition steering wheel (rim, spokes, buttons, airbag hub; de-badged)
            for (Tri t : raw) {
                float cxT = (t.x0 + t.x1 + t.x2) / 3f;
                float cyT = (t.y0 + t.y1 + t.y2) / 3f;
                float czT = (t.z0 + t.z1 + t.z2) / 3f;
                String lMat = t.matName.toLowerCase(Locale.ROOT);
                if (lMat.contains("logo") || lMat.contains("window") || lMat.contains("dash")) continue;
                if (cxT > -0.57f && cxT < -0.17f && cyT > 0.72f && cyT < 1.09f && czT > -0.445f && czT < -0.255f) {
                    sw.add(t.copy());
                }
            }
        } else if ("audi100".equals(donorId)) {
            List<Tri> cand = new ArrayList<>();
            for (Tri t : raw) {
                float cxT = (t.x0 + t.x1 + t.x2) / 3f;
                float cyT = (t.y0 + t.y1 + t.y2) / 3f;
                float czT = (t.z0 + t.z1 + t.z2) / 3f;
                String lm = t.matName.toLowerCase(Locale.ROOT);
                if (lm.contains("palettematerial002") && cxT > -0.64f && cxT < -0.18f
                        && cyT > 0.65f && cyT < 1.10f && czT > -0.68f && czT < -0.22f) {
                    cand.add(t.copy());
                }
            }
            sw = largestConnectedComponent(cand);
        } else if ("yugo".equals(donorId)) {
            List<Tri> cand = new ArrayList<>();
            for (Tri t : raw) {
                float cxT = (t.x0 + t.x1 + t.x2) / 3f;
                float cyT = (t.y0 + t.y1 + t.y2) / 3f;
                float czT = (t.z0 + t.z1 + t.z2) / 3f;
                String lm = t.matName.toLowerCase(Locale.ROOT);
                if (lm.contains("unutrasnjost") && cxT > -0.57f && cxT < -0.14f
                        && cyT > 0.80f && cyT < 1.22f && czT > -0.64f && czT < -0.34f) {
                    cand.add(t.copy());
                }
            }
            sw = largestConnectedComponent(cand);
        }

        if (sw.isEmpty()) return sw;

        // Align steering wheel rim plane to XY using 2D PCA in (Y, Z)
        double meanY = 0, meanZ = 0;
        for (Tri t : sw) {
            meanY += (t.y0 + t.y1 + t.y2) / 3.0;
            meanZ += (t.z0 + t.z1 + t.z2) / 3.0;
        }
        meanY /= sw.size();
        meanZ /= sw.size();
        double cyy = 0, czz = 0, cyz = 0;
        for (Tri t : sw) {
            double dy = (t.y0 + t.y1 + t.y2) / 3.0 - meanY;
            double dz = (t.z0 + t.z1 + t.z2) / 3.0 - meanZ;
            cyy += dy * dy;
            czz += dz * dz;
            cyz += dy * dz;
        }
        double tiltRad = 0.5 * Math.atan2(2.0 * cyz, cyy - czz);
        float cosA = (float) Math.cos(-tiltRad);
        float sinA = (float) Math.sin(-tiltRad);
        for (Tri t : sw) {
            float y0 = t.y0 - (float) meanY, z0 = t.z0 - (float) meanZ;
            t.y0 = y0 * cosA - z0 * sinA; t.z0 = y0 * sinA + z0 * cosA;
            float y1 = t.y1 - (float) meanY, z1 = t.z1 - (float) meanZ;
            t.y1 = y1 * cosA - z1 * sinA; t.z1 = y1 * sinA + z1 * cosA;
            float y2 = t.y2 - (float) meanY, z2 = t.z2 - (float) meanZ;
            t.y2 = y2 * cosA - z2 * sinA; t.z2 = y2 * sinA + z2 * cosA;
            float ny0 = t.ny0, nz0 = t.nz0; t.ny0 = ny0 * cosA - nz0 * sinA; t.nz0 = ny0 * sinA + nz0 * cosA;
            float ny1 = t.ny1, nz1 = t.nz1; t.ny1 = ny1 * cosA - nz1 * sinA; t.nz1 = ny1 * sinA + nz1 * cosA;
            float ny2 = t.ny2, nz2 = t.nz2; t.ny2 = ny2 * cosA - nz2 * sinA; t.nz2 = ny2 * sinA + nz2 * cosA;
        }

        // Trim any steering column shaft / stalk behind the hub
        float[] sb = bounds(sw);
        float maxZ = sb[5];
        float depthLimit = "carconcept".equals(donorId) ? 0.095f
                : ("bmw_m4".equals(donorId) ? 0.112f
                : ("audi100".equals(donorId) ? 0.072f : 0.056f));
        List<Tri> trimmed = new ArrayList<>(sw.size());
        for (Tri t : sw) {
            float czT = (t.z0 + t.z1 + t.z2) / 3f;
            if (czT >= maxZ - depthLimit) trimmed.add(t);
        }
        if (trimmed.size() >= 40) sw = trimmed;

        // Recenter X/Y/Z (for carconcept, center on the outer rim so hub & rim are concentric)
        sb = bounds(sw);
        float midX = (sb[0] + sb[1]) * 0.5f;
        float midY = (sb[2] + sb[3]) * 0.5f;
        float midZ = (sb[4] + sb[5]) * 0.5f;
        float curR = Math.max(0.05f, Math.max(sb[1] - sb[0], sb[3] - sb[2]) * 0.5f);
        float sc = targetRadius / curR;
        // Level carconcept's slight artist scene roll (~14 deg) so spoke bars sit dead horizontal
        float rollRad = "carconcept".equals(donorId) ? (float) Math.toRadians(14.0) : 0f;
        float cosR = (float) Math.cos(rollRad), sinR = (float) Math.sin(rollRad);

        for (Tri t : sw) {
            float x0 = (t.x0 - midX) * sc, y0 = (t.y0 - midY) * sc, z0 = (t.z0 - midZ) * sc;
            float x1 = (t.x1 - midX) * sc, y1 = (t.y1 - midY) * sc, z1 = (t.z1 - midZ) * sc;
            float x2 = (t.x2 - midX) * sc, y2 = (t.y2 - midY) * sc, z2 = (t.z2 - midZ) * sc;
            if (rollRad != 0f) {
                t.x0 = x0 * cosR - y0 * sinR; t.y0 = x0 * sinR + y0 * cosR; t.z0 = z0;
                t.x1 = x1 * cosR - y1 * sinR; t.y1 = x1 * sinR + y1 * cosR; t.z1 = z1;
                t.x2 = x2 * cosR - y2 * sinR; t.y2 = x2 * sinR + y2 * cosR; t.z2 = z2;
                float nx0 = t.nx0, ny0 = t.ny0; t.nx0 = nx0 * cosR - ny0 * sinR; t.ny0 = nx0 * sinR + ny0 * cosR;
                float nx1 = t.nx1, ny1 = t.ny1; t.nx1 = nx1 * cosR - ny1 * sinR; t.ny1 = nx1 * sinR + ny1 * cosR;
                float nx2 = t.nx2, ny2 = t.ny2; t.nx2 = nx2 * cosR - ny2 * sinR; t.ny2 = nx2 * sinR + ny2 * cosR;
            } else {
                t.x0 = x0; t.y0 = y0; t.z0 = z0;
                t.x1 = x1; t.y1 = y1; t.z1 = z1;
                t.x2 = x2; t.y2 = y2; t.z2 = z2;
            }
            t.section = SEC_STEERING_WHEEL;
            t.region = REG_FIXED;
            t.a = 1.0f;

            // Style each car's real 3D steering wheel cleanly to match its cockpit theme (de-badged)
            float cxT = (t.x0 + t.x1 + t.x2) / 3f;
            float cyT = (t.y0 + t.y1 + t.y2) / 3f;
            float rDist = (float) Math.hypot(cxT, cyT);
            String lm = (t.meshName + " " + t.matName).toLowerCase(Locale.ROOT);
            if ("carconcept".equals(cfg.id)) {
                if (lm.contains("steeringwheel04")) {
                    t.r = 0.68f; t.g = 0.71f; t.b = 0.76f; t.gloss = 0.82f; // Brushed aluminum twin spokes
                } else if (lm.contains("carmine") || lm.contains("steeringwheel01")) {
                    t.r = 0.64f; t.g = 0.15f; t.b = 0.17f; t.gloss = 0.24f; // Carmine alcantara grips
                } else if (lm.contains("steeringwheel02")) {
                    t.r = 0.15f; t.g = 0.16f; t.b = 0.20f; t.gloss = 0.44f; // Matte carbon outer rim
                } else {
                    t.r = 0.13f; t.g = 0.14f; t.b = 0.17f; t.gloss = 0.42f; // Matte carbon central hub boss
                }
            } else if ("bmw_m4".equals(cfg.id)) {
                // Native M4 Competition perforated black leather rim, satin silver M-Sport spoke bezel & shift paddles
                if (lm.contains("interior181")) {
                    t.r = 0.64f; t.g = 0.67f; t.b = 0.72f; t.gloss = 0.76f; // Brushed satin silver M-Sport trim & paddles
                } else if (rDist > targetRadius * 0.75f) {
                    t.r = 0.13f; t.g = 0.14f; t.b = 0.16f; t.gloss = 0.28f; // Thick perforated black M leather rim
                } else if (rDist < targetRadius * 0.34f) {
                    t.r = 0.15f; t.g = 0.16f; t.b = 0.18f; t.gloss = 0.24f; // Matte dark leather round airbag hub
                } else {
                    t.r = 0.20f; t.g = 0.22f; t.b = 0.25f; t.gloss = 0.38f; // Dark charcoal multifunction switch pods
                }
            } else if ("w123".equals(cfg.id)) {
                if (rDist > targetRadius * 0.74f) {
                    t.r = 0.46f; t.g = 0.25f; t.b = 0.11f; t.gloss = 0.78f; // glossy Zebrano walnut rim
                } else if (rDist > targetRadius * 0.40f) {
                    t.r = 0.66f; t.g = 0.68f; t.b = 0.72f; t.gloss = 0.82f; // brushed chrome classic spokes
                } else {
                    t.r = 0.20f; t.g = 0.16f; t.b = 0.13f; t.gloss = 0.24f; // espresso leather horn pad
                }
            } else if ("audi100".equals(cfg.id)) {
                if (rDist > targetRadius * 0.74f) {
                    t.r = 0.17f; t.g = 0.18f; t.b = 0.20f; t.gloss = 0.26f; // charcoal leather rim
                } else if (rDist > targetRadius * 0.40f) {
                    t.r = 0.29f; t.g = 0.31f; t.b = 0.35f; t.gloss = 0.38f; // satin dark titanium spokes
                } else {
                    t.r = 0.16f; t.g = 0.17f; t.b = 0.19f; t.gloss = 0.22f; // clean de-badged center pad
                }
            } else if ("niva".equals(cfg.id)) {
                if (rDist > targetRadius * 0.74f) {
                    t.r = 0.15f; t.g = 0.16f; t.b = 0.17f; t.gloss = 0.20f; // matte rugged rubber grip
                } else {
                    t.r = 0.26f; t.g = 0.28f; t.b = 0.30f; t.gloss = 0.34f; // utilitarian steel spokes & hub
                }
            } else { // yugo
                if (rDist > targetRadius * 0.74f) {
                    t.r = 0.18f; t.g = 0.19f; t.b = 0.21f; t.gloss = 0.24f; // classic charcoal vinyl rim
                } else {
                    t.r = 0.24f; t.g = 0.25f; t.b = 0.27f; t.gloss = 0.28f; // retro 2-spoke boss
                }
            }
        }
        recomputeSmoothNormals(sw, 42f);
        System.out.printf("  [SteeringWheel] %s <- %s: %d tris, tilt=%.1f deg, R=%.3fm%n",
                cfg.id, donorId, sw.size(), Math.toDegrees(tiltRad), targetRadius);
        return sw;
    }

    private static void previewSteeringWheels(Path glbDir, Path outDir) throws Exception {
        Files.createDirectories(outDir);
        String[] ids = {"audi100", "niva", "bmw_m4", "w123", "yugo", "carconcept"};
        for (int idx = 0; idx < ids.length; idx++) {
            CarConfig cfg = CONFIGS.get(ids[idx]);
            List<Tri> sw = extractRealSteeringWheel(cfg, glbDir);
            renderSteeringPreview(outDir.resolve("wheel_" + idx + "_" + ids[idx] + ".png"), sw);
        }
    }

    private static void renderSteeringPreview(Path outPng, List<Tri> tris) throws Exception {
        int W = 320, H = 320;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        float[] zbuf = new float[W * H];
        Arrays.fill(zbuf, Float.NEGATIVE_INFINITY);
        for (int y = 0; y < H; y++) {
            int bg = (255 << 24) | (24 << 16) | (28 << 8) | 36;
            for (int x = 0; x < W; x++) img.setRGB(x, y, bg);
        }
        // Slight 3/4 driver view: yaw 18 deg, pitch -12 deg
        float yaw = (float) Math.toRadians(18), pit = (float) Math.toRadians(-12);
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pit), sp = (float) Math.sin(pit);
        float scale = W * 2.15f;
        float lx = 0.35f, ly = 0.72f, lz = 0.60f;
        for (Tri t : tris) {
            float[][] p = new float[3][3];
            float[][] n = new float[3][3];
            float[] xs = {t.x0, t.x1, t.x2}, ys = {t.y0, t.y1, t.y2}, zs = {t.z0, t.z1, t.z2};
            float[] nxs = {t.nx0, t.nx1, t.nx2}, nys = {t.ny0, t.ny1, t.ny2}, nzs = {t.nz0, t.nz1, t.nz2};
            for (int k = 0; k < 3; k++) {
                float x1 = xs[k] * cy + zs[k] * sy;
                float z1 = -xs[k] * sy + zs[k] * cy;
                float y2 = ys[k] * cp - z1 * sp;
                float z2 = ys[k] * sp + z1 * cp;
                p[k][0] = W * 0.5f + x1 * scale;
                p[k][1] = H * 0.5f - y2 * scale;
                p[k][2] = z2;
                float nx1 = nxs[k] * cy + nzs[k] * sy;
                float nz1 = -nxs[k] * sy + nzs[k] * cy;
                n[k][0] = nx1;
                n[k][1] = nys[k] * cp - nz1 * sp;
                n[k][2] = nys[k] * sp + nz1 * cp;
            }
            int minX = Math.max(0, (int) Math.floor(Math.min(p[0][0], Math.min(p[1][0], p[2][0]))));
            int maxX = Math.min(W - 1, (int) Math.ceil(Math.max(p[0][0], Math.max(p[1][0], p[2][0]))));
            int minY = Math.max(0, (int) Math.floor(Math.min(p[0][1], Math.min(p[1][1], p[2][1]))));
            int maxY = Math.min(H - 1, (int) Math.ceil(Math.max(p[0][1], Math.max(p[1][1], p[2][1]))));
            float denom = (p[1][1] - p[2][1]) * (p[0][0] - p[2][0]) + (p[2][0] - p[1][0]) * (p[0][1] - p[2][1]);
            if (Math.abs(denom) < 1e-4f) continue;
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    float w0 = ((p[1][1] - p[2][1]) * (x - p[2][0]) + (p[2][0] - p[1][0]) * (y - p[2][1])) / denom;
                    float w1 = ((p[2][1] - p[0][1]) * (x - p[2][0]) + (p[0][0] - p[2][0]) * (y - p[2][1])) / denom;
                    float w2 = 1f - w0 - w1;
                    if (w0 < 0 || w1 < 0 || w2 < 0) continue;
                    float z = w0 * p[0][2] + w1 * p[1][2] + w2 * p[2][2];
                    int idx = y * W + x;
                    if (z > zbuf[idx]) {
                        zbuf[idx] = z;
                        float nx = w0 * n[0][0] + w1 * n[1][0] + w2 * n[2][0];
                        float ny = w0 * n[0][1] + w1 * n[1][1] + w2 * n[2][1];
                        float nz = w0 * n[0][2] + w1 * n[1][2] + w2 * n[2][2];
                        float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
                        nx /= nl; ny /= nl; nz /= nl;
                        float diff = Math.max(0f, Math.abs(nx * lx + ny * ly + nz * lz));
                        float lit = 0.28f + 0.72f * diff;
                        int rr = (int) (clamp01(t.r * lit) * 255);
                        int gg = (int) (clamp01(t.g * lit) * 255);
                        int bb = (int) (clamp01(t.b * lit) * 255);
                        img.setRGB(x, y, (255 << 24) | (rr << 16) | (gg << 8) | bb);
                    }
                }
            }
        }
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void patchIvMeshSteeringWheels(Path glbDir, Path modelsDir) throws Exception {
        String[] ids = {"audi100", "niva", "bmw_m4", "w123", "yugo", "carconcept"};
        for (int car = 0; car < ids.length; car++) {
            Path p = modelsDir.resolve("car_" + car + ".ivmesh");
            byte[] data = Files.readAllBytes(p);
            int pos = 0;
            int magic = readIntLE(data, pos); pos += 4;
            if (magic != MAGIC) throw new IllegalStateException("Bad magic in " + p);
            float[] bb = new float[6];
            for (int i = 0; i < 6; i++) { bb[i] = readFloatLE(data, pos); pos += 4; }
            float[] anchors = new float[4];
            for (int i = 0; i < 4; i++) { anchors[i] = readFloatLE(data, pos); pos += 4; }
            int secCount = readIntLE(data, pos); pos += 4;

            @SuppressWarnings("unchecked")
            List<Tri>[] sections = new List[SECTION_COUNT];
            for (int s = 0; s < SECTION_COUNT; s++) sections[s] = new ArrayList<>();

            for (int s = 0; s < secCount; s++) {
                int triCount = readIntLE(data, pos); pos += 4;
                byte[] regions = new byte[triCount];
                System.arraycopy(data, pos, regions, 0, triCount);
                pos += triCount;
                for (int t = 0; t < triCount; t++) {
                    Tri tri = new Tri();
                    tri.section = s;
                    tri.region = regions[t];
                    float[][] v = new float[3][11];
                    for (int k = 0; k < 3; k++) {
                        v[k][0] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][1] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][2] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][3] = data[pos++] / 127f;
                        v[k][4] = data[pos++] / 127f;
                        v[k][5] = data[pos++] / 127f;
                        v[k][6] = (data[pos++] & 0xFF) / 255f;
                        v[k][7] = (data[pos++] & 0xFF) / 255f;
                        v[k][8] = (data[pos++] & 0xFF) / 255f;
                        v[k][9] = (data[pos++] & 0xFF) / 255f;
                        int gb = data[pos++] & 0xFF;
                        v[k][10] = gb >= 250 ? 2.0f : (gb / 200f);
                    }
                    tri.x0 = v[0][0]; tri.y0 = v[0][1]; tri.z0 = v[0][2];
                    tri.nx0 = v[0][3]; tri.ny0 = v[0][4]; tri.nz0 = v[0][5];
                    tri.x1 = v[1][0]; tri.y1 = v[1][1]; tri.z1 = v[1][2];
                    tri.nx1 = v[1][3]; tri.ny1 = v[1][4]; tri.nz1 = v[1][5];
                    tri.x2 = v[2][0]; tri.y2 = v[2][1]; tri.z2 = v[2][2];
                    tri.nx2 = v[2][3]; tri.ny2 = v[2][4]; tri.nz2 = v[2][5];
                    tri.r = (v[0][6] + v[1][6] + v[2][6]) / 3f;
                    tri.g = (v[0][7] + v[1][7] + v[2][7]) / 3f;
                    tri.b = (v[0][8] + v[1][8] + v[2][8]) / 3f;
                    tri.a = (v[0][9] + v[1][9] + v[2][9]) / 3f;
                    tri.gloss = (v[0][10] + v[1][10] + v[2][10]) / 3f;
                    if (s < SEC_STEERING_WHEEL) sections[s].add(tri);
                }
            }
            CarConfig cfg = CONFIGS.get(ids[car]);
            sections[SEC_STEERING_WHEEL] = extractRealSteeringWheel(cfg, glbDir);
            writeIvMesh(p, bb, anchors, sections);
            System.out.printf("Patched %s: preserved %d body/int tris, added %d steer tris (%d KB)%n",
                    p.getFileName(), sections[0].size() + sections[1].size() + sections[6].size(),
                    sections[SEC_STEERING_WHEEL].size(), Files.size(p) / 1024);
        }
    }

    private static void rebuildAllCars(Path glbDir, Path modelsDir, Path thumbsDir) throws Exception {
        String[][] cars = {
            {"audi100", "audi100.glb", "car_0"},
            {"niva", "niva.glb", "car_1"},
            {"bmw_m4", "bmw_m4.glb", "car_2"},
            {"w123", "w123.glb", "car_3"},
            {"yugo", "yugo.glb", "car_4"},
            {"carconcept", "carconcept.glb", "car_5"}
        };
        for (String[] c : cars) {
            CarConfig cfg = CONFIGS.get(c[0]);
            convertModel(cfg, glbDir.resolve(c[1]),
                    modelsDir.resolve(c[2] + ".ivmesh"),
                    thumbsDir.resolve(c[2] + ".png"),
                    cfg.yawDeg, glbDir);
        }
    }

    // =========================================================================
    // Conversion Pipeline
    // =========================================================================

    private static void convertModel(CarConfig cfg, Path input, Path outMesh, Path outThumb, float yawDeg, Path glbDir) throws Exception {
        GltfData g = loadGltf(input);
        List<Tri> raw = extractAllTriangles(g, cfg);
        if (raw.isEmpty()) throw new IllegalStateException("No triangles extracted from " + input);

        float radY = (float) Math.toRadians(yawDeg);
        float radX = (float) Math.toRadians(cfg.pitchDeg);
        float cy = (float) Math.cos(radY), sy = (float) Math.sin(radY);
        float cx = (float) Math.cos(radX), sx = (float) Math.sin(radX);
        for (Tri t : raw) rotateTri(t, cx, sx, cy, sy);

        float[] bb = bounds(raw);
        float spanX = bb[1] - bb[0], spanZ = bb[5] - bb[4];
        if (spanX > spanZ * 1.15f) {
            for (Tri t : raw) rotateTri(t, 1f, 0f, 0f, 1f);
            bb = bounds(raw);
            spanZ = bb[5] - bb[4];
        }

        float scale = cfg.targetLength / Math.max(0.01f, spanZ);
        float midX = (bb[0] + bb[1]) * 0.5f;
        float minY = bb[2];
        float midZ = (bb[4] + bb[5]) * 0.5f;
        for (Tri t : raw) {
            t.x0 = (t.x0 - midX) * scale; t.y0 = (t.y0 - minY) * scale; t.z0 = (t.z0 - midZ) * scale;
            t.x1 = (t.x1 - midX) * scale; t.y1 = (t.y1 - minY) * scale; t.z1 = (t.z1 - midZ) * scale;
            t.x2 = (t.x2 - midX) * scale; t.y2 = (t.y2 - minY) * scale; t.z2 = (t.z2 - midZ) * scale;
        }
        bb = bounds(raw);
        float carW = bb[1] - bb[0], carH = bb[3] - bb[2], carL = bb[5] - bb[4];
        System.out.printf("[%s] Normalized: tris=%d  W=%.2fm H=%.2fm L=%.2fm (Z=[%.2f..%.2f])%n",
                cfg.id, raw.size(), carW, carH, carL, bb[4], bb[5]);

        // Detect dominant paint material if configured
        String dominantPaintMat = null;
        if (cfg.autoDetectPaintByDominance) {
            Map<String, Float> areaByMat = new HashMap<>();
            for (Tri t : raw) {
                String lm = (t.matName + " " + t.meshName).toLowerCase(Locale.ROOT);
                if (matchesAny(lm, cfg.glassMatKeywords) || matchesAny(lm, cfg.wheelKeywords)
                        || matchesAny(lm, cfg.interiorKeywords) || matchesAny(lm, cfg.headlightKeywords)
                        || matchesAny(lm, cfg.taillightKeywords)) continue;
                float cyT = (t.y0 + t.y1 + t.y2) / 3f;
                if (cyT < 0.25f) continue;
                float area = triArea(t);
                float lum = t.r * 0.299f + t.g * 0.587f + t.b * 0.114f;
                areaByMat.merge(t.matName, area * (lum > 0.12f ? 1.5f : 0.35f), Float::sum);
            }
            dominantPaintMat = areaByMat.entrySet().stream()
                    .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
            System.out.println("  Dominant paint mat: " + dominantPaintMat);
        }

        // Classify sections (and separate wheel geometry)
        List<Tri> wheelCandidates = new ArrayList<>();
        List<Tri> bodyTris = new ArrayList<>();
        for (Tri t : raw) {
            float cxT = (t.x0 + t.x1 + t.x2) / 3f;
            float cyT = (t.y0 + t.y1 + t.y2) / 3f;
            float czT = (t.z0 + t.z1 + t.z2) / 3f;
            String lMesh = t.meshName.toLowerCase(Locale.ROOT);
            String lMat = t.matName.toLowerCase(Locale.ROOT);
            String both = lMesh + " " + lMat;

            // Per-car de-badging & static steering wheel removal (replaced by live animated 3D steering wheel)
            if ("w123".equals(cfg.id) && !lMat.contains("body") && Math.abs(cxT) < 0.06f && cyT > 0.80f && czT < -2.02f) continue; // standing hood star
            if ("yugo".equals(cfg.id) && Math.abs(cxT) < 0.32f && cyT < 0.44f && czT < -1.84f) continue; // front plate
            if ("yugo".equals(cfg.id) && cxT > -0.57f && cxT < -0.14f && cyT > 0.78f && cyT < 1.24f && czT > -0.63f && czT < -0.32f) continue; // static steering wheel
            if ("niva".equals(cfg.id) && lMat.contains("tiremat") && cyT > 0.74f) continue; // tall vertical strut rods
            if ("audi100".equals(cfg.id) && lMat.contains("palettematerial003") && Math.abs(cxT) < 0.24f && cyT > 0.50f && cyT < 0.78f && czT < -2.12f) continue; // front rings badge
            if ("audi100".equals(cfg.id) && Math.abs(cxT) < 0.30f && cyT > 0.26f && cyT < 0.48f && czT < -2.31f) continue; // front bumper plate
            if ("audi100".equals(cfg.id) && cxT > -0.64f && cxT < -0.15f && cyT > 0.62f && cyT < 1.18f && czT > -0.66f && czT < -0.22f
                    && (lMat.contains("palettematerial002") || cyT < 1.10f)) continue; // static steering wheel
            if ("bmw_m4".equals(cfg.id) && cxT > -0.58f && cxT < -0.15f && cyT > 0.65f && cyT < 1.08f && czT > -0.49f && czT < -0.18f) continue; // static steering wheel
            if ("carconcept".equals(cfg.id) && lMesh.contains("steering")) continue; // center-mounted static wheel/column replaced by live animated steering wheel

            boolean isWheel = matchesAny(both, cfg.wheelKeywords);
            if (!isWheel && "w123".equals(cfg.id) && cyT < 0.65f && Math.abs(cxT) > 0.46f) {
                double dF = Math.hypot(cyT - 0.34f, czT + 1.44f);
                double dR = Math.hypot(cyT - 0.34f, czT - 1.32f);
                boolean inWheelOuter = (dF < 0.43f || dR < 0.43f);
                boolean inHubcap = (dF < 0.26f || dR < 0.26f) && Math.abs(cxT) > 0.56f;
                if ((inWheelOuter && (lMat.contains("rough_silver") || lMat.contains("blacktrim") || lMat.contains("chrome")))
                        || (inHubcap && lMat.contains("body"))) {
                    isWheel = true;
                }
            }
            if (!isWheel && "audi100".equals(cfg.id) && Math.abs(cxT) > 0.66f
                    && (Math.hypot(cyT - 0.33f, czT + 1.36f) < 0.345f || Math.hypot(cyT - 0.33f, czT - 1.32f) < 0.345f)) {
                isWheel = true;
            }
            if (isWheel) {
                wheelCandidates.add(t);
                continue;
            }

            boolean isGlass = matchesAny(both, cfg.glassMatKeywords) || (t.a < 0.85f && cyT > carH * 0.44f);
            boolean isHeadlight = !isGlass && matchesAny(both, cfg.headlightKeywords);
            boolean isTaillight = !isGlass && !isHeadlight && matchesAny(both, cfg.taillightKeywords);
            boolean isInterior = !isGlass && !isHeadlight && !isTaillight && matchesAny(both, cfg.interiorKeywords);

            // Per-car smart refinements for single-atlas / WebP models
            if ("audi100".equals(cfg.id)) {
                if (isGlass && czT < -2.05f && cyT < 0.84f) { isGlass = false; isHeadlight = true; }
                if (isGlass && czT > 2.08f && cyT < 0.94f) { isGlass = false; isTaillight = true; }
            }
            if ("niva".equals(cfg.id)) {
                // Shift Niva body down onto suspension height
                t.y0 = Math.max(0.24f, t.y0 - 0.30f);
                t.y1 = Math.max(0.24f, t.y1 - 0.30f);
                t.y2 = Math.max(0.24f, t.y2 - 0.30f);
                cyT = (t.y0 + t.y1 + t.y2) / 3f;
                float fnx = Math.abs(t.nx0 + t.nx1 + t.nx2) / 3f;
                float fny = Math.abs(t.ny0 + t.ny1 + t.ny2) / 3f;
                float fnz = Math.abs(t.nz0 + t.nz1 + t.nz2) / 3f;
                // Windshield, side windows, rear window
                if (cyT > 1.05f && cyT < 1.56f) {
                    if (czT < -0.35f && czT > -1.05f && Math.abs(cxT) < 0.72f && fnz > 0.45f) isGlass = true;
                    else if (czT > 1.38f && Math.abs(cxT) < 0.68f && fnz > 0.55f) isGlass = true;
                    else if (Math.abs(cxT) > 0.72f && czT > -0.60f && czT < 1.50f && fnx > 0.65f && fny < 0.40f) isGlass = true;
                }
                // Crisp circular round headlights & taillights (forward-facing lenses only)
                if (!isGlass && czT < -1.97f && fnz > 0.72f && Math.hypot(Math.abs(cxT) - 0.66f, cyT - 0.61f) < 0.088f) {
                    isHeadlight = true;
                }
                if (!isGlass && czT > 1.98f && cyT > 0.56f && cyT < 0.78f && Math.abs(cxT) > 0.68f && fnz > 0.55f) {
                    isTaillight = true;
                }
            }

            boolean isPaint = false;
            if (!isGlass && !isHeadlight && !isTaillight && !isInterior) {
                if (dominantPaintMat != null && dominantPaintMat.equals(t.matName)) isPaint = true;
                else if (matchesAny(lMat, cfg.paintMatKeywords)) isPaint = true;

                if (isPaint && "niva".equals(cfg.id)) {
                    float fnzAbs = Math.abs(t.nz0 + t.nz1 + t.nz2) / 3f;
                    // Front grille slats, lower bumpers, high side mirrors, roof antenna -> matte dark trim
                    if ((czT < -1.94f && cyT < 0.77f && fnzAbs > 0.45f && Math.abs(cxT) < 0.54f)
                            || cyT < 0.41f || (czT < -1.86f && cyT < 0.47f)
                            || (Math.abs(cxT) > 0.98f && cyT > 0.96f) || cyT > 1.66f) {
                        isPaint = false;
                        t.r = 0.14f; t.g = 0.15f; t.b = 0.17f; t.gloss = 0.25f;
                    }
                }
                if (isPaint && "audi100".equals(cfg.id) && cyT < 0.24f) isPaint = false;
                if (isPaint && "yugo".equals(cfg.id)) {
                    // Full front grille & lower bumper valence -> dark matte charcoal
                    if (czT < -1.76f && cyT < 0.78f && Math.abs(cxT) < 0.62f) {
                        isPaint = false;
                        t.r = 0.12f; t.g = 0.13f; t.b = 0.15f; t.gloss = 0.22f;
                    }
                }
                if (isPaint && "swastyy".equals(cfg.id)) {
                    float lum = t.r * 0.299f + t.g * 0.587f + t.b * 0.114f;
                    if (lum < 0.22f || lMesh.contains("bottom") || lMesh.contains("viper") || lMesh.contains("railing")) isPaint = false;
                }
            }

            if (isGlass) {
                t.section = SEC_GLASS;
                t.r = 0.12f; t.g = 0.17f; t.b = 0.23f; t.a = 0.58f; t.gloss = 0.95f;
            } else if (isHeadlight) {
                t.section = SEC_HEADLIGHTS;
                t.r = 0.96f; t.g = 0.96f; t.b = 0.91f; t.a = 1.0f; t.gloss = 2.0f;
            } else if (isTaillight) {
                t.section = SEC_BRAKELIGHTS;
                t.r = 0.88f; t.g = 0.13f; t.b = 0.10f; t.a = 1.0f; t.gloss = 2.0f;
            } else if (isInterior) {
                t.section = SEC_INTERIOR;
                if ("yugo".equals(cfg.id)) {
                    boolean seatZone = czT > -0.25f && Math.abs(cxT) < 0.70f;
                    t.r = seatZone ? 0.34f : 0.25f;
                    t.g = seatZone ? 0.32f : 0.26f;
                    t.b = seatZone ? 0.30f : 0.29f;
                    t.gloss = seatZone ? 0.14f : 0.22f;
                } else if ("audi100".equals(cfg.id)) {
                    t.r = 0.24f; t.g = 0.25f; t.b = 0.28f;
                    t.gloss = 0.22f;
                } else if ("bmw_m4".equals(cfg.id)) {
                    float lum = t.r * 0.299f + t.g * 0.587f + t.b * 0.114f;
                    t.r = clamp01(t.r * 0.82f + 0.08f);
                    t.g = clamp01(t.g * 0.82f + 0.08f);
                    t.b = clamp01(t.b * 0.82f + 0.09f);
                    t.gloss = lum > 0.52f ? 0.58f : 0.24f;
                } else {
                    t.r = clamp01(t.r * 0.78f + 0.08f);
                    t.g = clamp01(t.g * 0.78f + 0.08f);
                    t.b = clamp01(t.b * 0.78f + 0.09f);
                    t.gloss = 0.20f;
                }
                t.a = 1.0f;
            } else if (isPaint) {
                t.section = SEC_BODY_PAINT;
                float ao = 0.88f + 0.12f * clamp01(cyT / Math.max(0.8f, carH));
                t.r = ao; t.g = ao; t.b = ao; t.a = 1.0f; t.gloss = 0.88f;
            } else {
                t.section = SEC_TRIM;
                // Darken untextured white-fallback trim materials (WebP models) to crisp charcoal/satin metal
                if ("audi100".equals(cfg.id) || "yugo".equals(cfg.id)) {
                    float lum = t.r * 0.299f + t.g * 0.587f + t.b * 0.114f;
                    if (lum > 0.72f) {
                        boolean inAudiCabin = "audi100".equals(cfg.id) && Math.abs(cxT) < 0.78f && czT > -1.02f && czT < 0.90f && cyT > 0.44f && cyT < 1.32f;
                        if (inAudiCabin) {
                            t.section = SEC_INTERIOR;
                            boolean seatZone = czT > -0.25f && Math.abs(cxT) < 0.68f && cyT < 1.22f;
                            t.r = seatZone ? 0.30f : 0.24f;
                            t.g = seatZone ? 0.31f : 0.25f;
                            t.b = seatZone ? 0.34f : 0.28f;
                            t.gloss = seatZone ? 0.16f : 0.24f;
                        } else {
                            boolean chromeZone = !"audi100".equals(cfg.id) && (cyT > 0.42f && cyT < 0.76f && (czT < -1.80f || czT > 1.80f));
                            t.r = chromeZone ? 0.56f : 0.14f;
                            t.g = chromeZone ? 0.58f : 0.15f;
                            t.b = chromeZone ? 0.62f : 0.17f;
                            t.gloss = chromeZone ? 0.82f : 0.28f;
                        }
                    }
                } else {
                    t.r = clamp01(t.r * 0.86f + 0.05f);
                    t.g = clamp01(t.g * 0.86f + 0.05f);
                    t.b = clamp01(t.b * 0.86f + 0.06f);
                }
                t.a = 1.0f;
            }
            t.region = REG_FIXED;
            bodyTris.add(t);
        }

        // Recompute body-only bounds
        float[] bodyBb = bodyTris.isEmpty() ? bb : bounds(bodyTris);
        float bodyW = bodyBb[1] - bodyBb[0], bodyH = bodyBb[3] - bodyBb[2], bodyL = bodyBb[5] - bodyBb[4];

        // Extract single clean wheel + anchors
        float[] wheelAnchors = detectWheelAnchors(wheelCandidates, bodyW, bodyL, cfg);
        if ("audi100".equals(cfg.id)) { wheelAnchors[0] = 0.710f; wheelAnchors[1] = -1.36f; wheelAnchors[2] = 1.32f; wheelAnchors[3] = 0.36f; }
        if ("w123".equals(cfg.id)) { wheelAnchors[0] = 0.738f; wheelAnchors[1] = -1.40f; wheelAnchors[2] = 1.34f; wheelAnchors[3] = 0.36f; }
        if ("niva".equals(cfg.id)) { wheelAnchors[0] = 0.885f; wheelAnchors[1] = -1.32f; wheelAnchors[2] = 1.18f; wheelAnchors[3] = 0.38f; }
        if ("bmw_m4".equals(cfg.id)) { wheelAnchors[0] = 0.785f; }
        if ("carconcept".equals(cfg.id)) { wheelAnchors[0] = 1.018f; wheelAnchors[1] = -1.34f; wheelAnchors[2] = 1.36f; wheelAnchors[3] = 0.37f; }
        if ("yugo".equals(cfg.id)) { wheelAnchors[0] = 0.772f; wheelAnchors[1] = -1.16f; wheelAnchors[2] = 1.14f; wheelAnchors[3] = 0.34f; }

        List<Tri> singleWheel;
        if ("bmw_m4".equals(cfg.id)) {
            List<Tri> extracted = extractSingleWheel(wheelCandidates, wheelAnchors, cfg);
            singleWheel = upgradeExtractedWheelWithSmoothTire(extracted, 0.36f, 0.280f, 0.252f);
        } else if ("niva".equals(cfg.id)) {
            singleWheel = buildDetailedWheel(0.36f, 0.255f, 5, true); // rugged off-road tire & 5-spoke steelie
        } else if ("carconcept".equals(cfg.id)) {
            singleWheel = buildDetailedWheel(0.36f, 0.290f, 10, false); // wide low-profile 10-spoke forged supercar wheel
        } else if ("w123".equals(cfg.id)) {
            singleWheel = buildDetailedWheel(0.36f, 0.220f, 8, false); // classic euro bundt alloy
        } else if ("yugo".equals(cfg.id)) {
            singleWheel = buildDetailedWheel(0.36f, 0.205f, 4, false); // compact euro 4-spoke alloy
        } else {
            singleWheel = buildDetailedWheel(0.36f, 0.235f, 6, false); // clean 6-spoke sport sedan alloy
        }

        // Fix inverted/corrupted source vertex normals on Niva's hood vent and Audi 100's doors
        if ("niva".equals(cfg.id) || "audi100".equals(cfg.id)) {
            recomputeSmoothNormals(bodyTris, 44f);
        }

        // Use Quadric Error Metric (QEM) edge-collapse decimation (preserves exact silhouette,
        // sharp styling creases, and original artist smooth normals — ZERO "dented" wobble!)
        if (bodyTris.size() > cfg.maxTris) {
            bodyTris = decimateQem(bodyTris, cfg.maxTris);
        }
        if (singleWheel.size() > 5200) {
            singleWheel = decimateQem(singleWheel, 5200);
        }

        // Subdivide only huge flat paint triangles (> 0.38m) while interpolating original smooth normals
        bodyTris = subdivideLargePaintTris(bodyTris, 0.38f, cfg.maxTris + 1600);

        // Classify detachable regions AFTER decimation so seams are clean
        for (Tri t : bodyTris) {
            float cxT = (t.x0 + t.x1 + t.x2) / 3f;
            float cyT = (t.y0 + t.y1 + t.y2) / 3f;
            float czT = (t.z0 + t.z1 + t.z2) / 3f;
            t.region = classifyRegion(t, cxT, cyT, czT, bodyW, bodyH, bodyL, cfg);
        }

        // Add inner dark structural chassis/engine bay & bespoke fitted interiors + modeled exhaust tips
        addUnderbodyChassis(bodyTris, bodyW, bodyH, bodyL);
        addBespokeInteriorAndExhaust(bodyTris, cfg);

        // Extract real 3D steering wheel from CC-BY 4.0 GLB assets
        List<Tri> steeringWheelTris = extractRealSteeringWheel(cfg, glbDir);

        @SuppressWarnings("unchecked")
        List<Tri>[] sections = new List[SECTION_COUNT];
        for (int s = 0; s < SECTION_COUNT; s++) sections[s] = new ArrayList<>();
        for (Tri t : bodyTris) sections[t.section].add(t);
        sections[SEC_WHEEL].addAll(singleWheel);
        sections[SEC_STEERING_WHEEL].addAll(steeringWheelTris);

        System.out.printf("  Final [%s]: paint=%d trim=%d glass=%d head=%d tail=%d wheel=%d interior=%d steer=%d (total=%d) W=%.2f H=%.2f L=%.2f wTrack=%.2f fZ=%.2f rZ=%.2f%n",
                cfg.id, sections[0].size(), sections[1].size(), sections[2].size(),
                sections[3].size(), sections[4].size(), sections[5].size(), sections[6].size(),
                sections[7].size(), bodyTris.size() + singleWheel.size() + steeringWheelTris.size(),
                bodyW, bodyH, bodyL, wheelAnchors[0], wheelAnchors[1], wheelAnchors[2]);

        Files.createDirectories(outMesh.getParent());
        writeIvMesh(outMesh, bodyBb, wheelAnchors, sections);

        Files.createDirectories(outThumb.getParent());
        renderStudioThumbnail(outThumb, sections, wheelAnchors, cfg.paintR, cfg.paintG, cfg.paintB, bodyW, bodyH, bodyL);
        System.out.printf("  Wrote %s (%d KB) and %s%n",
                outMesh.getFileName(), Files.size(outMesh) / 1024, outThumb.getFileName());
    }

    private static byte classifyRegion(Tri t, float cx, float cy, float cz, float carW, float carH, float carL, CarConfig cfg) {
        String lm = t.meshName.toLowerCase(Locale.ROOT);
        float halfL = carL * 0.5f;
        float halfW = carW * 0.5f;
        if (lm.contains("front_bumper") || lm.contains("bumper_f")) return REG_FRONT_BUMPER;
        if (lm.contains("rear_bumper") || lm.contains("bumper_r")) return REG_REAR_BUMPER;
        if (lm.contains("hood") || lm.contains("bonnet")) return REG_HOOD;
        if (lm.contains("trunk") || lm.contains("tailgate") || lm.contains("back_door") || lm.contains("hatch") || lm.contains("boot")) return REG_TRUNK;
        if (lm.contains("door_left") || lm.contains("door_fl") || lm.contains("left_door")) return REG_LEFT_DOOR;
        if (lm.contains("door_right") || lm.contains("door_fr") || lm.contains("right_door")) return REG_RIGHT_DOOR;

        if (t.section == SEC_HEADLIGHTS || t.section == SEC_BRAKELIGHTS || t.section == SEC_INTERIOR) return REG_FIXED;
        if (cz < -halfL * 0.85f && cy < carH * 0.48f) return REG_FRONT_BUMPER;
        if (cz > halfL * 0.85f && cy < carH * 0.50f) return REG_REAR_BUMPER;
        if (cz < -halfL * 0.42f && cz > -halfL * 0.86f && Math.abs(cx) < halfW * 0.72f && cy > carH * 0.46f) return REG_HOOD;
        if (cz > halfL * 0.44f && cz < halfL * 0.90f && Math.abs(cx) < halfW * 0.72f && cy > carH * 0.44f) return REG_TRUNK;
        if (cz > -halfL * 0.38f && cz < halfL * 0.38f && Math.abs(cx) > halfW * 0.72f
                && cy > carH * 0.22f && cy < carH * (t.section == SEC_GLASS ? 0.92f : 0.70f)) {
            return cx < 0f ? REG_LEFT_DOOR : REG_RIGHT_DOOR;
        }
        return REG_FIXED;
    }

    private static float[] detectWheelAnchors(List<Tri> wheelTris, float carW, float carL, CarConfig cfg) {
        float defaultTrack = carW * 0.435f;
        float defaultFZ = -carL * 0.305f;
        float defaultRZ = carL * 0.298f;
        float defaultR = cfg.isPickupOrSuv ? 0.37f : 0.35f;
        if (wheelTris.isEmpty()) return new float[]{defaultTrack, defaultFZ, defaultRZ, defaultR};

        double fx = 0, fz = 0, rx = 0, rz = 0;
        int fc = 0, rc = 0;
        float fMinY = 1e9f, fMaxY = -1e9f;
        for (Tri t : wheelTris) {
            if (matchesAny((t.meshName + " " + t.matName).toLowerCase(Locale.ROOT), cfg.wheelAnchorExclude)) continue;
            float cx = (t.x0 + t.x1 + t.x2) / 3f;
            float cy = (t.y0 + t.y1 + t.y2) / 3f;
            float cz = (t.z0 + t.z1 + t.z2) / 3f;
            if (cy > 0.92f) continue;
            if (cx < -0.25f && cz < -0.35f && cz > -carL * 0.46f) {
                fx += cx; fz += cz; fc++;
                fMinY = Math.min(fMinY, Math.min(t.y0, Math.min(t.y1, t.y2)));
                fMaxY = Math.max(fMaxY, Math.max(t.y0, Math.max(t.y1, t.y2)));
            } else if (cx < -0.25f && cz > 0.35f && cz < carL * 0.46f) {
                rx += cx; rz += cz; rc++;
            }
        }
        if (fc < 12 || rc < 12) return new float[]{defaultTrack, defaultFZ, defaultRZ, defaultR};
        float trackX = (float) (Math.abs(fx / fc) + Math.abs(rx / rc)) * 0.5f;
        float fWheelZ = (float) (fz / fc);
        float rWheelZ = (float) (rz / rc);
        float radius = (fMaxY - fMinY) * 0.5f;
        if (radius < 0.24f || radius > 0.46f) radius = defaultR;
        // Clamp track cleanly inside fender width
        trackX = Math.max(carW * 0.38f, Math.min(carW * 0.455f, trackX));
        return new float[]{trackX, fWheelZ, rWheelZ, radius};
    }

    private static List<Tri> extractSingleWheel(List<Tri> wheelTris, float[] anchors, CarConfig cfg) {
        List<Tri> fl = new ArrayList<>();
        float tx = -anchors[0], fz = anchors[1], r = anchors[3];
        for (Tri t : wheelTris) {
            if (matchesAny((t.meshName + " " + t.matName).toLowerCase(Locale.ROOT), cfg.wheelAnchorExclude)) continue;
            float cx = (t.x0 + t.x1 + t.x2) / 3f;
            float cy = (t.y0 + t.y1 + t.y2) / 3f;
            float cz = (t.z0 + t.z1 + t.z2) / 3f;
            if (cx < -0.15f && cz < -0.15f && cy < 0.90f && Math.hypot(cx - tx, cz - fz) < r * 1.38f) {
                fl.add(t.copy());
            }
        }
        if (fl.size() < 24) return buildFallbackWheel(0.36f, 0.24f);
        float[] bb = bounds(fl);
        float cx = (bb[0] + bb[1]) * 0.5f;
        float cy = (bb[2] + bb[3]) * 0.5f;
        float cz = (bb[4] + bb[5]) * 0.5f;
        float rad = Math.max(0.18f, Math.max(bb[3] - bb[2], bb[5] - bb[4]) * 0.5f);
        float sc = 0.36f / rad;
        for (Tri t : fl) {
            t.x0 = (t.x0 - cx) * sc; t.y0 = (t.y0 - cy) * sc; t.z0 = (t.z0 - cz) * sc;
            t.x1 = (t.x1 - cx) * sc; t.y1 = (t.y1 - cy) * sc; t.z1 = (t.z1 - cz) * sc;
            t.x2 = (t.x2 - cx) * sc; t.y2 = (t.y2 - cy) * sc; t.z2 = (t.z2 - cz) * sc;
            float radDist = (float) Math.hypot((t.y0 + t.y1 + t.y2) / 3f, (t.z0 + t.z1 + t.z2) / 3f);
            boolean untexturedWheel = "audi100".equals(cfg.id) || "niva".equals(cfg.id) || "yugo".equals(cfg.id) || "carconcept".equals(cfg.id);
            if (radDist < 0.082f) {
                // De-badged gunmetal centercap
                t.r = 0.20f; t.g = 0.21f; t.b = 0.24f; t.gloss = 0.65f;
            } else if (untexturedWheel) {
                float rimCutoff = "carconcept".equals(cfg.id) ? 0.255f : 0.225f;
                if (radDist > rimCutoff) {
                    // Matte dark rubber tire tread & sidewall
                    t.r = 0.11f; t.g = 0.115f; t.b = 0.125f; t.gloss = 0.16f;
                } else {
                    // Brushed metallic alloy spokes
                    t.r = 0.60f; t.g = 0.63f; t.b = 0.68f; t.gloss = 0.85f;
                }
            }
            t.section = SEC_WHEEL;
            t.region = REG_FIXED;
        }
        return fl;
    }

    private static List<Tri> buildDetailedWheel(float radius, float width, int spokes, boolean offroad) {
        List<Tri> out = new ArrayList<>();
        int segs = 64;
        float hw = width * 0.5f;
        float rimR = radius * (offroad ? 0.56f : 0.69f);
        buildSmoothTireMesh(out, radius, width, rimR, offroad, segs);

        float lipR = rimR * 0.905f;
        float stepR = rimR * 0.955f;
        float hubR = rimR * 0.28f;
        float dishX = -hw * 0.70f;
        float lipX = -hw * 0.90f;
        float brakeX = -hw * 0.22f;

        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            // Inner wheel well backing disc
            addSmoothTri(out, hw * 0.72f, 0f, 0f, 1f, 0f, 0f,
                    hw * 0.72f, c0 * rimR, s0 * rimR, 1f, 0f, 0f,
                    hw * 0.72f, c1 * rimR, s1 * rimR, 1f, 0f, 0f,
                    0.12f, 0.13f, 0.15f, 0.20f, SEC_WHEEL);

            // Outer polished rim flange + stepped lip (smooth radial normals)
            addSmoothQuad(out,
                    lipX, c0 * stepR, s0 * stepR, -0.78f, 0.62f * c0, 0.62f * s0,
                    lipX, c1 * stepR, s1 * stepR, -0.78f, 0.62f * c1, 0.62f * s1,
                    lipX - 0.008f, c1 * rimR, s1 * rimR, -0.88f, 0.47f * c1, 0.47f * s1,
                    lipX - 0.008f, c0 * rimR, s0 * rimR, -0.88f, 0.47f * c0, 0.47f * s0,
                    0.74f, 0.77f, 0.82f, 0.92f, SEC_WHEEL);
            addSmoothQuad(out,
                    dishX, c0 * lipR, s0 * lipR, -0.45f, -0.89f * c0, -0.89f * s0,
                    dishX, c1 * lipR, s1 * lipR, -0.45f, -0.89f * c1, -0.89f * s1,
                    lipX, c1 * stepR, s1 * stepR, -0.60f, -0.80f * c1, -0.80f * s1,
                    lipX, c0 * stepR, s0 * stepR, -0.60f, -0.80f * c0, -0.80f * s0,
                    0.66f, 0.69f, 0.75f, 0.88f, SEC_WHEEL);

            // Deep inner rim barrel
            addSmoothQuad(out,
                    hw * 0.72f, c0 * lipR, s0 * lipR, 0f, -c0, -s0,
                    hw * 0.72f, c1 * lipR, s1 * lipR, 0f, -c1, -s1,
                    dishX, c1 * lipR, s1 * lipR, 0f, -c1, -s1,
                    dishX, c0 * lipR, s0 * lipR, 0f, -c0, -s0,
                    0.24f, 0.26f, 0.30f, 0.56f, SEC_WHEEL);

            // Ventilated steel brake disc rotor + friction sweep band + center rotor hat
            float rotorOuter = lipR * 0.82f;
            float rotorInner = lipR * 0.44f;
            addSmoothQuad(out,
                    brakeX, c0 * rotorInner, s0 * rotorInner, -1f, 0f, 0f,
                    brakeX, c1 * rotorInner, s1 * rotorInner, -1f, 0f, 0f,
                    brakeX, c1 * rotorOuter, s1 * rotorOuter, -1f, 0f, 0f,
                    brakeX, c0 * rotorOuter, s0 * rotorOuter, -1f, 0f, 0f,
                    0.44f, 0.46f, 0.50f, 0.76f, SEC_WHEEL);
            addSmoothTri(out,
                    brakeX - 0.012f, 0f, 0f, -1f, 0f, 0f,
                    brakeX - 0.008f, c1 * rotorInner, s1 * rotorInner, -1f, 0f, 0f,
                    brakeX - 0.008f, c0 * rotorInner, s0 * rotorInner, -1f, 0f, 0f,
                    0.18f, 0.19f, 0.22f, 0.45f, SEC_WHEEL);

            // Beveled center hub cap
            float capX = dishX - 0.016f;
            addSmoothTri(out,
                    capX - 0.005f, 0f, 0f, -1f, 0f, 0f,
                    capX, c1 * hubR, s1 * hubR, -0.92f, 0.39f * c1, 0.39f * s1,
                    capX, c0 * hubR, s0 * hubR, -0.92f, 0.39f * c0, 0.39f * s0,
                    0.20f, 0.22f, 0.25f, 0.72f, SEC_WHEEL);
        }

        // 3D beveled alloy spokes with solid side walls
        float spokeHalfAng = (float) (Math.PI / Math.max(12, spokes * 3.4));
        float sxFront = dishX - 0.006f;
        float sxOuter = lipX - 0.002f;
        float spokeDepth = 0.016f;
        float alloyR = offroad ? 0.58f : 0.72f;
        float alloyG = offroad ? 0.60f : 0.75f;
        float alloyB = offroad ? 0.64f : 0.80f;
        for (int k = 0; k < spokes; k++) {
            float a = (float) (k * 2.0 * Math.PI / spokes);
            float a0 = a - spokeHalfAng, a1 = a + spokeHalfAng;
            float a0o = a - spokeHalfAng * 0.68f, a1o = a + spokeHalfAng * 0.68f;
            float y0i = (float) Math.cos(a0) * hubR, z0i = (float) Math.sin(a0) * hubR;
            float y1i = (float) Math.cos(a1) * hubR, z1i = (float) Math.sin(a1) * hubR;
            float y0o = (float) Math.cos(a0o) * lipR, z0o = (float) Math.sin(a0o) * lipR;
            float y1o = (float) Math.cos(a1o) * lipR, z1o = (float) Math.sin(a1o) * lipR;
            // Front face
            addQuad(out, sxFront, y0i, z0i, sxFront, y1i, z1i, sxOuter, y1o, z1o, sxOuter, y0o, z0o,
                    alloyR, alloyG, alloyB, 0.90f, SEC_WHEEL);
            // Left & right bevel return walls for solid 3D thickness
            addQuad(out, sxFront + spokeDepth, y0i, z0i, sxFront, y0i, z0i,
                    sxOuter, y0o, z0o, sxOuter + spokeDepth, y0o, z0o,
                    alloyR * 0.62f, alloyG * 0.62f, alloyB * 0.64f, 0.75f, SEC_WHEEL);
            addQuad(out, sxFront, y1i, z1i, sxFront + spokeDepth, y1i, z1i,
                    sxOuter + spokeDepth, y1o, z1o, sxOuter, y1o, z1o,
                    alloyR * 0.62f, alloyG * 0.62f, alloyB * 0.64f, 0.75f, SEC_WHEEL);
        }

        // 5 metallic hex lug nuts around center cap
        float lugCircleR = hubR * 1.38f;
        float lugR = hubR * 0.22f;
        float lugBaseX = dishX - 0.008f;
        float lugTipX = lugBaseX - 0.012f;
        for (int l = 0; l < 5; l++) {
            float la = (float) (l * 2.0 * Math.PI / 5.0);
            float ly = (float) Math.cos(la) * lugCircleR;
            float lz = (float) Math.sin(la) * lugCircleR;
            for (int h = 0; h < 6; h++) {
                float h0 = (float) (h * 2.0 * Math.PI / 6.0);
                float h1 = (float) ((h + 1) * 2.0 * Math.PI / 6.0);
                float dy0 = (float) Math.cos(h0) * lugR, dz0 = (float) Math.sin(h0) * lugR;
                float dy1 = (float) Math.cos(h1) * lugR, dz1 = (float) Math.sin(h1) * lugR;
                addSmoothTri(out, lugTipX, ly, lz, -1f, 0f, 0f,
                        lugTipX, ly + dy1, lz + dz1, -1f, 0f, 0f,
                        lugTipX, ly + dy0, lz + dz0, -1f, 0f, 0f,
                        0.76f, 0.78f, 0.82f, 0.92f, SEC_WHEEL);
                addQuad(out, lugBaseX, ly + dy0, lz + dz0, lugBaseX, ly + dy1, lz + dz1,
                        lugTipX, ly + dy1, lz + dz1, lugTipX, ly + dy0, lz + dz0,
                        0.55f, 0.57f, 0.62f, 0.85f, SEC_WHEEL);
            }
        }
        return out;
    }

    /**
     * Builds a smooth 64-segment tire mesh with rounded shoulders, sidewall bulge,
     * rim protector lip, and three circumferential tread grooves using analytical vertex normals.
     */
    private static void buildSmoothTireMesh(List<Tri> out, float radius, float width, float rimR,
                                            boolean offroad, int segs) {
        float hw = width * 0.5f;
        float shoulderR = rimR + (radius - rimR) * 0.76f;
        float midR = rimR + (radius - rimR) * 0.44f;
        float grooveR = radius - (offroad ? 0.007f : 0.005f);
        float shCrownR = radius * 0.980f;
        float shUpperR = radius * 0.945f;

        // Profile points: { x, r, nx, nr, colorShade, gloss, sharpBreak }
        // Going from outer bead -> outer sidewall -> tread crown (with grooves) -> inner sidewall -> inner bead
        float[][] prof = new float[][]{
                {-hw * 0.88f, rimR * 0.985f, -0.60f, -0.80f, 0.13f, 0.20f, 0f},
                {-hw * 0.98f, rimR * 1.035f, -0.96f, -0.28f, 0.14f, 0.24f, 0f}, // rim protector lip
                {-hw * 1.03f, midR,          -0.99f,  0.10f, 0.14f, 0.24f, 0f}, // outer sidewall bulge
                {-hw * 0.99f, shUpperR,      -0.84f,  0.54f, 0.13f, 0.22f, 0f},
                {-hw * 0.90f, shCrownR,      -0.46f,  0.89f, 0.12f, 0.18f, 0f}, // rounded outer shoulder
                {-hw * 0.76f, radius,        -0.08f,  0.99f, 0.11f, 0.15f, 0f}, // outer tread rib
                {-hw * 0.44f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // groove 1 edge
                {-hw * 0.42f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f}, // groove 1 bottom
                {-hw * 0.34f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f},
                {-hw * 0.32f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // center-left rib
                {-hw * 0.04f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // center groove
                {-hw * 0.03f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f},
                { hw * 0.03f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f},
                { hw * 0.04f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // center-right rib
                { hw * 0.32f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // groove 3
                { hw * 0.34f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f},
                { hw * 0.42f, grooveR,        0.00f,  1.00f, 0.07f, 0.10f, 1f},
                { hw * 0.44f, radius,         0.00f,  1.00f, 0.11f, 0.15f, 1f}, // inner tread rib
                { hw * 0.76f, radius,         0.08f,  0.99f, 0.11f, 0.15f, 0f},
                { hw * 0.90f, shCrownR,       0.46f,  0.89f, 0.11f, 0.16f, 0f}, // rounded inner shoulder
                { hw * 0.99f, shUpperR,       0.84f,  0.54f, 0.11f, 0.18f, 0f},
                { hw * 1.02f, midR,           0.99f,  0.10f, 0.11f, 0.18f, 0f}, // inner sidewall bulge
                { hw * 0.96f, shoulderR * 0.65f, 0.97f, -0.22f, 0.11f, 0.16f, 0f},
                { hw * 0.86f, rimR * 0.985f,  0.60f, -0.80f, 0.10f, 0.14f, 0f}
        };

        for (int p = 0; p < prof.length - 1; p++) {
            float[] p0 = prof[p], p1 = prof[p + 1];
            float shade = (p0[4] + p1[4]) * 0.5f;
            float gloss = (p0[5] + p1[5]) * 0.5f;
            float rCol = shade, gCol = shade * 1.03f, bCol = shade * 1.10f;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / segs);
                float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                addSmoothQuad(out,
                        p0[0], c0 * p0[1], s0 * p0[1], p0[2], p0[3] * c0, p0[3] * s0,
                        p0[0], c1 * p0[1], s1 * p0[1], p0[2], p0[3] * c1, p0[3] * s1,
                        p1[0], c1 * p1[1], s1 * p1[1], p1[2], p1[3] * c1, p1[3] * s1,
                        p1[0], c0 * p1[1], s0 * p1[1], p1[2], p1[3] * c0, p1[3] * s0,
                        rCol, gCol, bCol, gloss, SEC_WHEEL);
            }
        }
        if (offroad) {
            int lugs = 24;
            for (int i = 0; i < lugs; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / lugs);
                float a1 = (float) ((i + 0.48) * 2.0 * Math.PI / lugs);
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float rLug = radius + 0.005f;
                addSmoothQuad(out,
                        -hw * 0.92f, c0 * (radius - 0.008f), s0 * (radius - 0.008f), -0.3f, 0.95f * c0, 0.95f * s0,
                        -hw * 0.92f, c1 * (radius - 0.008f), s1 * (radius - 0.008f), -0.3f, 0.95f * c1, 0.95f * s1,
                        -hw * 0.72f, c1 * rLug, s1 * rLug, 0f, c1, s1,
                        -hw * 0.72f, c0 * rLug, s0 * rLug, 0f, c0, s0,
                        0.10f, 0.105f, 0.115f, 0.14f, SEC_WHEEL);
            }
        }
    }

    private static List<Tri> upgradeExtractedWheelWithSmoothTire(List<Tri> extractedRimAndTire,
                                                                  float radius, float width, float rimCutoffR) {
        List<Tri> out = new ArrayList<>();
        for (Tri t : extractedRimAndTire) {
            float cy = (t.y0 + t.y1 + t.y2) / 3f;
            float cz = (t.z0 + t.z1 + t.z2) / 3f;
            float rad = (float) Math.hypot(cy, cz);
            if (rad <= rimCutoffR) {
                Tri copy = t.copy();
                copy.section = SEC_WHEEL;
                copy.region = REG_FIXED;
                out.add(copy);
            }
        }
        buildSmoothTireMesh(out, radius, width, rimCutoffR - 0.004f, false, 64);
        // Inner wheel well backing disc so wheel looks solid from opposite side
        int segs = 64;
        float hw = width * 0.5f;
        float innerR = rimCutoffR - 0.006f;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            addSmoothTri(out,
                    hw * 0.72f, 0f, 0f, 1f, 0f, 0f,
                    hw * 0.72f, (float) Math.cos(a0) * innerR, (float) Math.sin(a0) * innerR, 1f, 0f, 0f,
                    hw * 0.72f, (float) Math.cos(a1) * innerR, (float) Math.sin(a1) * innerR, 1f, 0f, 0f,
                    0.12f, 0.13f, 0.15f, 0.20f, SEC_WHEEL);
        }
        return out;
    }

    private static void upgradeIvMeshWheels(Path modelsDir) throws Exception {
        float[] flushTrackX = { 0.710f, 0.885f, 0.785f, 0.738f, 0.772f, 1.018f };
        for (int car = 0; car < 6; car++) {
            Path p = modelsDir.resolve("car_" + car + ".ivmesh");
            byte[] data = Files.readAllBytes(p);
            int pos = 0;
            int magic = readIntLE(data, pos); pos += 4;
            if (magic != MAGIC) throw new IllegalStateException("Bad magic in " + p);
            float[] bb = new float[6];
            for (int i = 0; i < 6; i++) { bb[i] = readFloatLE(data, pos); pos += 4; }
            float[] anchors = new float[4];
            for (int i = 0; i < 4; i++) { anchors[i] = readFloatLE(data, pos); pos += 4; }
            int secCount = readIntLE(data, pos); pos += 4;

            @SuppressWarnings("unchecked")
            List<Tri>[] sections = new List[SECTION_COUNT];
            for (int s = 0; s < SECTION_COUNT; s++) sections[s] = new ArrayList<>();

            for (int s = 0; s < secCount; s++) {
                int triCount = readIntLE(data, pos); pos += 4;
                byte[] regions = new byte[triCount];
                System.arraycopy(data, pos, regions, 0, triCount);
                pos += triCount;
                for (int t = 0; t < triCount; t++) {
                    Tri tri = new Tri();
                    tri.section = s;
                    tri.region = regions[t];
                    float[][] v = new float[3][11];
                    for (int k = 0; k < 3; k++) {
                        v[k][0] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][1] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][2] = readShortLE(data, pos) / 2000f; pos += 2;
                        v[k][3] = data[pos++] / 127f;
                        v[k][4] = data[pos++] / 127f;
                        v[k][5] = data[pos++] / 127f;
                        v[k][6] = (data[pos++] & 0xFF) / 255f;
                        v[k][7] = (data[pos++] & 0xFF) / 255f;
                        v[k][8] = (data[pos++] & 0xFF) / 255f;
                        v[k][9] = (data[pos++] & 0xFF) / 255f;
                        int gb = data[pos++] & 0xFF;
                        v[k][10] = gb >= 250 ? 2.0f : (gb / 200f);
                    }
                    tri.x0 = v[0][0]; tri.y0 = v[0][1]; tri.z0 = v[0][2];
                    tri.nx0 = v[0][3]; tri.ny0 = v[0][4]; tri.nz0 = v[0][5];
                    tri.x1 = v[1][0]; tri.y1 = v[1][1]; tri.z1 = v[1][2];
                    tri.nx1 = v[1][3]; tri.ny1 = v[1][4]; tri.nz1 = v[1][5];
                    tri.x2 = v[2][0]; tri.y2 = v[2][1]; tri.z2 = v[2][2];
                    tri.nx2 = v[2][3]; tri.ny2 = v[2][4]; tri.nz2 = v[2][5];
                    tri.r = (v[0][6] + v[1][6] + v[2][6]) / 3f;
                    tri.g = (v[0][7] + v[1][7] + v[2][7]) / 3f;
                    tri.b = (v[0][8] + v[1][8] + v[2][8]) / 3f;
                    tri.a = (v[0][9] + v[1][9] + v[2][9]) / 3f;
                    tri.gloss = (v[0][10] + v[1][10] + v[2][10]) / 3f;
                    if (s < SECTION_COUNT) sections[s].add(tri);
                }
            }

            anchors[0] = flushTrackX[car];
            if (car == 2) {
                sections[SEC_WHEEL] = upgradeExtractedWheelWithSmoothTire(sections[SEC_WHEEL], 0.36f, 0.280f, 0.252f);
            } else if (car == 1) {
                sections[SEC_WHEEL] = buildDetailedWheel(0.36f, 0.255f, 5, true);
            } else if (car == 5) {
                sections[SEC_WHEEL] = buildDetailedWheel(0.36f, 0.290f, 10, false);
            } else if (car == 3) {
                sections[SEC_WHEEL] = buildDetailedWheel(0.36f, 0.220f, 8, false);
            } else if (car == 4) {
                sections[SEC_WHEEL] = buildDetailedWheel(0.36f, 0.205f, 4, false);
            } else {
                sections[SEC_WHEEL] = buildDetailedWheel(0.36f, 0.235f, 6, false);
            }

            writeIvMesh(p, bb, anchors, sections);
            System.out.printf("Upgraded %s: trackX=%.3f, wheelTris=%d%n",
                    p.getFileName(), anchors[0], sections[SEC_WHEEL].size());
        }
    }

    private static int readIntLE(byte[] d, int p) {
        return (d[p] & 0xFF) | ((d[p + 1] & 0xFF) << 8)
                | ((d[p + 2] & 0xFF) << 16) | ((d[p + 3] & 0xFF) << 24);
    }

    private static short readShortLE(byte[] d, int p) {
        return (short) ((d[p] & 0xFF) | ((d[p + 1] & 0xFF) << 8));
    }

    private static float readFloatLE(byte[] d, int p) {
        return Float.intBitsToFloat(readIntLE(d, p));
    }

    private static List<Tri> buildFallbackWheel(float radius, float width) {
        return buildDetailedWheel(radius, width, 6, false);
    }

    private static void addUnderbodyChassis(List<Tri> tris, float carW, float carH, float carL) {
        float hw = carW * 0.31f;
        float fz = -carL * 0.38f, rz = carL * 0.36f;
        float yBot = 0.19f, yTop = Math.min(0.54f, carH * 0.38f);
        // Engine bay block kept strictly ahead of the cabin firewall
        addBox(tris, 0f, yBot + (yTop - yBot) * 0.5f, -carL * 0.31f, hw * 0.74f, (yTop - yBot) * 0.40f, carL * 0.095f,
                0.13f, 0.14f, 0.16f, 0.32f, SEC_TRIM);
        // Low flat underbody pan below cabin floor
        addBox(tris, 0f, yBot + 0.025f, (fz + rz) * 0.5f, hw, 0.025f, (rz - fz) * 0.46f,
                0.09f, 0.10f, 0.11f, 0.18f, SEC_TRIM);
    }

    private static void addBespokeInteriorAndExhaust(List<Tri> tris, CarConfig cfg) {
        if ("niva".equals(cfg.id)) {
            // Modeled steel rear-left exhaust tip under bumper (matches VehicleCatalog exhaustTips)
            addExhaustPipe(tris, -0.48f, 0.25f, 2.08f, 0.032f, 0.18f, 0.64f, 0.66f, 0.70f);
            // Sealed firewall & floor pan (eliminates all engine-bay / front-tire see-through)
            addBox(tris, 0f, 0.68f, -0.82f, 0.80f, 0.36f, 0.035f, 0.14f, 0.15f, 0.17f, 0.12f, SEC_INTERIOR);
            addBox(tris, 0f, 0.34f, 0.08f, 0.78f, 0.03f, 0.90f, 0.13f, 0.14f, 0.15f, 0.10f, SEC_INTERIOR);
            // Aluminum pedals in driver footwell
            for (float px : new float[]{-0.48f, -0.37f, -0.26f}) {
                addBox(tris, px, 0.46f, -0.76f, 0.032f, 0.055f, 0.012f, 0.56f, 0.58f, 0.62f, 0.65f, SEC_INTERIOR);
            }
            // Sculpted utilitarian 4x4 dashboard (fitted cleanly to sill y=1.04, z=-0.77)
            addBox(tris, 0f, 0.96f, -0.64f, 0.78f, 0.075f, 0.18f, 0.22f, 0.23f, 0.25f, 0.20f, SEC_INTERIOR);
            addBox(tris, 0f, 0.85f, -0.60f, 0.77f, 0.085f, 0.14f, 0.17f, 0.18f, 0.20f, 0.16f, SEC_INTERIOR);
            // Driver instrument binnacle shroud (houses live animated cluster at x=-0.36, y=0.96, z=-0.47)
            addBox(tris, -0.36f, 1.045f, -0.56f, 0.22f, 0.018f, 0.11f, 0.18f, 0.19f, 0.21f, 0.22f, SEC_INTERIOR);
            addBox(tris, -0.57f, 0.96f, -0.56f, 0.018f, 0.085f, 0.11f, 0.18f, 0.19f, 0.21f, 0.22f, SEC_INTERIOR);
            addBox(tris, -0.15f, 0.96f, -0.56f, 0.018f, 0.085f, 0.11f, 0.18f, 0.19f, 0.21f, 0.22f, SEC_INTERIOR);
            addBox(tris, -0.36f, 0.96f, -0.51f, 0.20f, 0.078f, 0.015f, 0.08f, 0.09f, 0.11f, 0.14f, SEC_INTERIOR);
            // Steering column shaft
            addCylZ(tris, -0.36f, 0.89f, -0.56f, -0.36f, 0.92f, -0.38f, 0.032f, 12, 0.20f, 0.21f, 0.23f, 0.28f, SEC_INTERIOR);
            // Center stack: rugged vents, 4x4 rocker switches, climate sliders
            addBox(tris, 0.04f, 0.94f, -0.47f, 0.14f, 0.075f, 0.025f, 0.12f, 0.13f, 0.15f, 0.18f, SEC_INTERIOR);
            for (int v = 0; v < 4; v++) {
                addBox(tris, 0.04f, 0.985f - v * 0.018f, -0.452f, 0.11f, 0.005f, 0.012f, 0.38f, 0.40f, 0.43f, 0.35f, SEC_INTERIOR);
            }
            for (int sw = 0; sw < 4; sw++) {
                addBox(tris, -0.05f + sw * 0.06f, 0.855f, -0.46f, 0.018f, 0.014f, 0.014f,
                        sw == 0 ? 0.78f : 0.34f, sw == 0 ? 0.22f : 0.36f, sw == 0 ? 0.18f : 0.38f, 0.35f, SEC_INTERIOR);
            }
            // Passenger glove shelf & off-road grab handle bar
            addBox(tris, 0.44f, 0.89f, -0.47f, 0.24f, 0.055f, 0.02f, 0.16f, 0.17f, 0.19f, 0.18f, SEC_INTERIOR);
            addBox(tris, 0.44f, 0.96f, -0.43f, 0.22f, 0.014f, 0.014f, 0.46f, 0.48f, 0.50f, 0.42f, SEC_INTERIOR);
            addBox(tris, 0.24f, 0.96f, -0.46f, 0.016f, 0.016f, 0.032f, 0.28f, 0.30f, 0.32f, 0.30f, SEC_INTERIOR);
            addBox(tris, 0.64f, 0.96f, -0.46f, 0.016f, 0.016f, 0.032f, 0.28f, 0.30f, 0.32f, 0.30f, SEC_INTERIOR);
            // Transmission tunnel + main gearbox lever + 4WD transfer-case hi/lo lever
            addBox(tris, 0f, 0.46f, -0.18f, 0.14f, 0.14f, 0.56f, 0.16f, 0.17f, 0.19f, 0.16f, SEC_INTERIOR);
            addCylY(tris, -0.02f, 0.58f, 0.82f, -0.28f, 0.012f, 10, 0.58f, 0.60f, 0.64f, 0.72f, SEC_INTERIOR);
            addCylY(tris, -0.02f, 0.81f, 0.86f, -0.28f, 0.028f, 12, 0.14f, 0.15f, 0.17f, 0.32f, SEC_INTERIOR);
            addCylY(tris, 0.07f, 0.58f, 0.74f, -0.14f, 0.010f, 10, 0.48f, 0.50f, 0.54f, 0.65f, SEC_INTERIOR);
            addCylY(tris, 0.07f, 0.73f, 0.77f, -0.14f, 0.022f, 10, 0.18f, 0.19f, 0.21f, 0.28f, SEC_INTERIOR);
            // Inner door cards & armrests
            for (float s : new float[]{-1f, 1f}) {
                addBox(tris, s * 0.79f, 0.74f, 0.08f, 0.035f, 0.28f, 0.86f, 0.20f, 0.22f, 0.23f, 0.16f, SEC_INTERIOR);
                addBox(tris, s * 0.74f, 0.82f, 0.02f, 0.045f, 0.030f, 0.34f, 0.28f, 0.30f, 0.31f, 0.22f, SEC_INTERIOR);
                addBox(tris, s * 0.74f, 0.90f, -0.18f, 0.015f, 0.018f, 0.08f, 0.55f, 0.57f, 0.60f, 0.62f, SEC_INTERIOR);
            }
            // Rugged contoured seats (omit driver headrest so look-back stays clear)
            addBespokeSeat(tris, -0.38f, 0.58f, 0.16f, 0.24f, 0.46f, true, 0.28f, 0.30f, 0.27f, 0.20f, 0.21f, 0.20f);
            addBespokeSeat(tris, 0.38f, 0.58f, 0.16f, 0.24f, 0.46f, false, 0.28f, 0.30f, 0.27f, 0.20f, 0.21f, 0.20f);
            addBox(tris, 0f, 0.62f, 0.95f, 0.68f, 0.08f, 0.24f, 0.26f, 0.28f, 0.25f, 0.14f, SEC_INTERIOR);
            addBox(tris, 0f, 0.90f, 1.15f, 0.68f, 0.24f, 0.07f, 0.24f, 0.26f, 0.23f, 0.14f, SEC_INTERIOR);
            // Interior rear-view mirror housing & slim roof-flush sun visors
            addBox(tris, 0f, 1.445f, -0.37f, 0.115f, 0.032f, 0.014f, 0.13f, 0.14f, 0.16f, 0.22f, SEC_INTERIOR);
            addBox(tris, 0f, 1.495f, -0.37f, 0.011f, 0.036f, 0.012f, 0.18f, 0.19f, 0.21f, 0.25f, SEC_INTERIOR);
            for (float s : new float[]{-1f, 1f}) {
                addBox(tris, s * 0.38f, 1.54f, -0.32f, 0.17f, 0.008f, 0.055f, 0.26f, 0.27f, 0.28f, 0.14f, SEC_INTERIOR);
            }
        } else if ("w123".equals(cfg.id)) {
            // Modeled classic chrome rear-left exhaust tip
            addExhaustPipe(tris, -0.46f, 0.27f, 2.35f, 0.030f, 0.20f, 0.74f, 0.76f, 0.80f);
            // Sealed dark-espresso firewall & palomino carpet floor pan
            addBox(tris, 0f, 0.66f, -1.04f, 0.76f, 0.34f, 0.04f, 0.18f, 0.14f, 0.11f, 0.14f, SEC_INTERIOR);
            addBox(tris, 0f, 0.32f, 0.05f, 0.74f, 0.03f, 1.05f, 0.28f, 0.22f, 0.16f, 0.10f, SEC_INTERIOR);
            for (float px : new float[]{-0.46f, -0.35f, -0.24f}) {
                addBox(tris, px, 0.44f, -0.96f, 0.030f, 0.052f, 0.012f, 0.52f, 0.52f, 0.54f, 0.55f, SEC_INTERIOR);
            }
            // Iconic 1980s Mercedes W123 horizontal dashboard (sill y=0.99, z=-1.06)
            addBox(tris, 0f, 0.92f, -0.84f, 0.74f, 0.070f, 0.22f, 0.22f, 0.17f, 0.13f, 0.22f, SEC_INTERIOR);
            addBox(tris, 0f, 0.81f, -0.80f, 0.73f, 0.075f, 0.17f, 0.42f, 0.32f, 0.22f, 0.18f, SEC_INTERIOR);
            // Glossy Zebrano walnut woodgrain fascia strip (cleanly to right of instrument binnacle) & sloping center console
            addBox(tris, 0.28f, 0.845f, -0.625f, 0.43f, 0.042f, 0.016f, 0.44f, 0.24f, 0.11f, 0.76f, SEC_INTERIOR);
            addBox(tris, 0.04f, 0.67f, -0.635f, 0.16f, 0.14f, 0.028f, 0.42f, 0.22f, 0.10f, 0.74f, SEC_INTERIOR);
            // 4 iconic chrome-ringed circular Mercedes air vents
            for (float vx : new float[]{-0.64f, -0.02f, 0.10f, 0.64f}) {
                addCylZ(tris, vx, 0.88f, -0.635f, vx, 0.88f, -0.612f, 0.034f, 14, 0.74f, 0.76f, 0.79f, 0.85f, SEC_INTERIOR);
                addCylZ(tris, vx, 0.88f, -0.630f, vx, 0.88f, -0.609f, 0.026f, 14, 0.10f, 0.10f, 0.11f, 0.18f, SEC_INTERIOR);
            }
            // Classic Becker radio faceplate & 3 chrome-bezel rotary climate dials
            addBox(tris, 0.04f, 0.74f, -0.618f, 0.11f, 0.032f, 0.010f, 0.12f, 0.12f, 0.13f, 0.25f, SEC_INTERIOR);
            addBox(tris, 0.04f, 0.74f, -0.610f, 0.095f, 0.008f, 0.004f, 0.72f, 0.74f, 0.76f, 0.78f, SEC_INTERIOR);
            for (float kx : new float[]{-0.03f, 0.04f, 0.11f}) {
                addCylZ(tris, kx, 0.66f, -0.625f, kx, 0.66f, -0.602f, 0.018f, 12, 0.14f, 0.14f, 0.15f, 0.35f, SEC_INTERIOR);
                addCylZ(tris, kx, 0.66f, -0.620f, kx, 0.66f, -0.600f, 0.022f, 12, 0.70f, 0.72f, 0.74f, 0.80f, SEC_INTERIOR);
            }
            // Deep-recessed Mercedes instrument binnacle (houses live cluster at x=-0.36, y=0.90, z=-0.62)
            addBox(tris, -0.36f, 0.995f, -0.71f, 0.22f, 0.020f, 0.12f, 0.20f, 0.16f, 0.12f, 0.24f, SEC_INTERIOR);
            addBox(tris, -0.57f, 0.90f, -0.71f, 0.018f, 0.092f, 0.12f, 0.20f, 0.16f, 0.12f, 0.24f, SEC_INTERIOR);
            addBox(tris, -0.15f, 0.90f, -0.71f, 0.018f, 0.092f, 0.12f, 0.20f, 0.16f, 0.12f, 0.24f, SEC_INTERIOR);
            addBox(tris, -0.36f, 0.90f, -0.66f, 0.20f, 0.082f, 0.015f, 0.07f, 0.08f, 0.09f, 0.14f, SEC_INTERIOR);
            // Steering column shaft
            addCylZ(tris, -0.36f, 0.83f, -0.70f, -0.36f, 0.86f, -0.51f, 0.030f, 12, 0.18f, 0.15f, 0.13f, 0.28f, SEC_INTERIOR);
            // Center tunnel + gated chrome shifter with walnut knob
            addBox(tris, 0.02f, 0.48f, -0.14f, 0.15f, 0.15f, 0.62f, 0.36f, 0.28f, 0.20f, 0.16f, SEC_INTERIOR);
            addBox(tris, 0.02f, 0.635f, -0.36f, 0.11f, 0.012f, 0.20f, 0.44f, 0.24f, 0.11f, 0.76f, SEC_INTERIOR);
            addCylY(tris, 0.02f, 0.64f, 0.79f, -0.38f, 0.010f, 10, 0.76f, 0.78f, 0.82f, 0.88f, SEC_INTERIOR);
            addCylY(tris, 0.02f, 0.78f, 0.84f, -0.38f, 0.026f, 12, 0.40f, 0.22f, 0.10f, 0.72f, SEC_INTERIOR);
            // Palomino-tan door cards with walnut trim strips & chrome handles
            for (float s : new float[]{-1f, 1f}) {
                addBox(tris, s * 0.74f, 0.68f, -0.02f, 0.032f, 0.27f, 0.96f, 0.48f, 0.37f, 0.25f, 0.16f, SEC_INTERIOR);
                addBox(tris, s * 0.705f, 0.84f, -0.05f, 0.015f, 0.025f, 0.82f, 0.44f, 0.24f, 0.11f, 0.72f, SEC_INTERIOR);
                addBox(tris, s * 0.695f, 0.75f, -0.06f, 0.042f, 0.028f, 0.36f, 0.36f, 0.27f, 0.18f, 0.20f, SEC_INTERIOR);
                addBox(tris, s * 0.700f, 0.81f, -0.24f, 0.014f, 0.016f, 0.08f, 0.75f, 0.77f, 0.80f, 0.85f, SEC_INTERIOR);
            }
            // Plush palomino-tan seats
            addBespokeSeat(tris, -0.37f, 0.53f, 0.04f, 0.24f, 0.42f, true, 0.56f, 0.43f, 0.28f, 0.44f, 0.33f, 0.21f);
            addBespokeSeat(tris, 0.37f, 0.53f, 0.04f, 0.24f, 0.42f, false, 0.56f, 0.43f, 0.28f, 0.44f, 0.33f, 0.21f);
            addBox(tris, 0f, 0.55f, 0.82f, 0.64f, 0.08f, 0.26f, 0.54f, 0.41f, 0.27f, 0.14f, SEC_INTERIOR);
            addBox(tris, 0f, 0.82f, 1.03f, 0.64f, 0.24f, 0.07f, 0.50f, 0.38f, 0.25f, 0.14f, SEC_INTERIOR);
            // Interior rear-view mirror & slim roof-flush sun visors
            addBox(tris, 0f, 1.26f, -0.59f, 0.112f, 0.030f, 0.014f, 0.16f, 0.14f, 0.13f, 0.24f, SEC_INTERIOR);
            addBox(tris, 0f, 1.305f, -0.59f, 0.011f, 0.036f, 0.012f, 0.22f, 0.20f, 0.18f, 0.28f, SEC_INTERIOR);
            for (float s : new float[]{-1f, 1f}) {
                addBox(tris, s * 0.35f, 1.34f, -0.53f, 0.17f, 0.008f, 0.055f, 0.56f, 0.48f, 0.38f, 0.14f, SEC_INTERIOR);
            }
        } else if ("carconcept".equals(cfg.id)) {
            // Sculpted matte-carbon rear diffuser + twin large-bore titanium supercar exhausts + LED taillight bar
            addBox(tris, 0f, 0.27f, 2.24f, 0.54f, 0.10f, 0.045f, 0.11f, 0.12f, 0.14f, 0.35f, SEC_TRIM);
            for (float fx : new float[]{-0.42f, -0.29f, 0.29f, 0.42f}) {
                addBox(tris, fx, 0.25f, 2.285f, 0.010f, 0.085f, 0.040f, 0.14f, 0.15f, 0.17f, 0.40f, SEC_TRIM);
            }
            addExhaustPipe(tris, -0.17f, 0.28f, 2.345f, 0.046f, 0.18f, 0.74f, 0.77f, 0.82f);
            addExhaustPipe(tris, 0.17f, 0.28f, 2.345f, 0.046f, 0.18f, 0.74f, 0.77f, 0.82f);
            // Sleek full-width glowing crimson supercar LED taillight strip
            addBox(tris, 0f, 0.625f, 2.29f, 0.72f, 0.020f, 0.022f, 0.92f, 0.12f, 0.10f, 2.0f, SEC_BRAKELIGHTS);
            addBox(tris, 0f, 0.625f, 2.275f, 0.76f, 0.032f, 0.016f, 0.09f, 0.10f, 0.12f, 0.55f, SEC_TRIM);

            // Sealed matte-carbon firewall & low race footwell
            addBox(tris, 0f, 0.56f, -1.12f, 0.88f, 0.34f, 0.04f, 0.12f, 0.13f, 0.15f, 0.24f, SEC_INTERIOR);
            addBox(tris, 0f, 0.24f, -0.12f, 0.82f, 0.025f, 0.96f, 0.11f, 0.12f, 0.14f, 0.18f, SEC_INTERIOR);
            for (float px : new float[]{-0.46f, -0.35f, -0.24f}) {
                addBox(tris, px, 0.36f, -1.04f, 0.030f, 0.055f, 0.012f, 0.66f, 0.68f, 0.72f, 0.78f, SEC_INTERIOR);
            }
            // Wraparound matte-carbon & crimson-alcantara supercar dash bridge (recessed cleanly behind live gauge cluster)
            addBox(tris, 0f, 0.815f, -0.88f, 0.82f, 0.052f, 0.24f, 0.14f, 0.15f, 0.18f, 0.36f, SEC_INTERIOR);
            addBox(tris, 0.32f, 0.815f, -0.605f, 0.48f, 0.048f, 0.045f, 0.14f, 0.15f, 0.18f, 0.36f, SEC_INTERIOR);
            addBox(tris, 0f, 0.725f, -0.80f, 0.80f, 0.058f, 0.18f, 0.44f, 0.13f, 0.15f, 0.20f, SEC_INTERIOR);
            addBox(tris, 0.32f, 0.855f, -0.565f, 0.44f, 0.008f, 0.010f, 0.76f, 0.18f, 0.20f, 0.48f, SEC_INTERIOR);
            // Sculpted carbon digital instrument hood (cleanly frames live cluster at x=-0.36, y=0.835, z=-0.572)
            addBox(tris, -0.36f, 0.915f, -0.615f, 0.205f, 0.014f, 0.095f, 0.13f, 0.14f, 0.17f, 0.44f, SEC_INTERIOR);
            addBox(tris, -0.36f, 0.922f, -0.525f, 0.195f, 0.006f, 0.008f, 0.76f, 0.18f, 0.20f, 0.52f, SEC_INTERIOR);
            addBox(tris, -0.555f, 0.835f, -0.615f, 0.015f, 0.078f, 0.095f, 0.13f, 0.14f, 0.17f, 0.44f, SEC_INTERIOR);
            addBox(tris, -0.165f, 0.835f, -0.615f, 0.015f, 0.078f, 0.095f, 0.13f, 0.14f, 0.17f, 0.44f, SEC_INTERIOR);
            addBox(tris, -0.36f, 0.835f, -0.595f, 0.185f, 0.070f, 0.012f, 0.05f, 0.06f, 0.09f, 0.18f, SEC_INTERIOR);
            // Carbon steering column sleeve
            addCylZ(tris, -0.36f, 0.74f, -0.64f, -0.36f, 0.77f, -0.44f, 0.026f, 12, 0.16f, 0.17f, 0.20f, 0.42f, SEC_INTERIOR);
            // Fighter-jet floating carbon center spine connecting seamlessly to dash
            addBox(tris, 0f, 0.55f, -0.32f, 0.11f, 0.16f, 0.56f, 0.14f, 0.15f, 0.18f, 0.36f, SEC_INTERIOR);
            addBox(tris, 0f, 0.715f, -0.34f, 0.095f, 0.012f, 0.46f, 0.22f, 0.24f, 0.28f, 0.55f, SEC_INTERIOR);
            addCylY(tris, 0f, 0.725f, 0.742f, -0.48f, 0.022f, 14, 0.86f, 0.18f, 0.16f, 0.65f, SEC_INTERIOR);
            for (int t = 0; t < 4; t++) {
                addBox(tris, -0.045f + t * 0.030f, 0.732f, -0.38f, 0.006f, 0.014f, 0.010f, 0.72f, 0.75f, 0.80f, 0.82f, SEC_INTERIOR);
            }
            // Frameless supercar interior rear-view mirror
            addBox(tris, 0f, 1.07f, -0.21f, 0.105f, 0.028f, 0.012f, 0.12f, 0.13f, 0.15f, 0.35f, SEC_INTERIOR);
            addBox(tris, 0f, 1.115f, -0.20f, 0.010f, 0.036f, 0.012f, 0.16f, 0.17f, 0.20f, 0.35f, SEC_INTERIOR);
        } else if ("audi100".equals(cfg.id)) {
            // Recessed dark gauge backing inside Audi's real sculpted binnacle + clean steering column sleeve
            addBox(tris, -0.39f, 0.90f, -0.665f, 0.165f, 0.058f, 0.012f, 0.07f, 0.08f, 0.10f, 0.14f, SEC_INTERIOR);
            addCylZ(tris, -0.39f, 0.85f, -0.64f, -0.39f, 0.89f, -0.46f, 0.026f, 12, 0.18f, 0.19f, 0.21f, 0.28f, SEC_INTERIOR);
        } else if ("bmw_m4".equals(cfg.id)) {
            // Recessed dark digital gauge backing flush inside M4's curved cockpit hood + steering column sleeve
            addBox(tris, -0.36f, 0.88f, -0.615f, 0.158f, 0.056f, 0.010f, 0.05f, 0.06f, 0.08f, 0.18f, SEC_INTERIOR);
            addCylZ(tris, -0.36f, 0.84f, -0.58f, -0.36f, 0.87f, -0.38f, 0.026f, 12, 0.16f, 0.17f, 0.19f, 0.34f, SEC_INTERIOR);
        } else if ("yugo".equals(cfg.id)) {
            // Recessed dark gauge backing inside Yugo's real 4-pod cluster + steering column sleeve
            addBox(tris, -0.36f, 1.03f, -0.665f, 0.155f, 0.056f, 0.010f, 0.07f, 0.08f, 0.09f, 0.14f, SEC_INTERIOR);
            addCylZ(tris, -0.36f, 0.98f, -0.65f, -0.36f, 1.01f, -0.47f, 0.024f, 12, 0.18f, 0.19f, 0.21f, 0.24f, SEC_INTERIOR);
        }
    }

    private static void addExhaustPipe(List<Tri> out, float x, float y, float zTip, float radius, float len,
                                       float r, float g, float b) {
        float zStart = zTip - len;
        addCylZ(out, x, y, zStart, x, y, zTip, radius, 16, r, g, b, 0.86f, SEC_TRIM);
        // Dark soot-lined inner bore at the tailpipe mouth
        addCylZ(out, x, y, zTip - 0.03f, x, y, zTip + 0.002f, radius * 0.78f, 14, 0.04f, 0.04f, 0.05f, 0.10f, SEC_TRIM);
        int segs = 14;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs), a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Outer rim bevel
            addQuad(out, x + c0 * radius, y + s0 * radius, zTip, x + c1 * radius, y + s1 * radius, zTip,
                    x + c1 * radius * 0.78f, y + s1 * radius * 0.78f, zTip, x + c0 * radius * 0.78f, y + s0 * radius * 0.78f, zTip,
                    r, g, b, 0.90f, SEC_TRIM);
            // Deep recessed dark bore cap
            addTriSimple(out, x, y, zTip - 0.025f,
                    x + c0 * radius * 0.78f, y + s0 * radius * 0.78f, zTip - 0.025f,
                    x + c1 * radius * 0.78f, y + s1 * radius * 0.78f, zTip - 0.025f,
                    0.03f, 0.03f, 0.04f, 0.08f, SEC_TRIM);
        }
    }

    private static void addBespokeSeat(List<Tri> out, float cx, float baseY, float cz, float halfW, float backH,
                                       boolean omitHeadrest, float r, float g, float b, float br, float bg, float bb) {
        // Seat cushion + side bolsters
        addBox(out, cx, baseY, cz, halfW, 0.07f, 0.24f, r, g, b, 0.16f, SEC_INTERIOR);
        addBox(out, cx - halfW * 0.86f, baseY + 0.05f, cz, 0.045f, 0.045f, 0.22f, br, bg, bb, 0.18f, SEC_INTERIOR);
        addBox(out, cx + halfW * 0.86f, baseY + 0.05f, cz, 0.045f, 0.045f, 0.22f, br, bg, bb, 0.18f, SEC_INTERIOR);
        // Reclined backrest + side bolsters
        float backZ = cz + 0.22f;
        float backMidY = baseY + 0.06f + backH * 0.5f;
        addBox(out, cx, backMidY, backZ, halfW * 0.88f, backH * 0.5f, 0.065f, r, g, b, 0.16f, SEC_INTERIOR);
        addBox(out, cx - halfW * 0.80f, backMidY, backZ - 0.03f, 0.045f, backH * 0.44f, 0.055f, br, bg, bb, 0.18f, SEC_INTERIOR);
        addBox(out, cx + halfW * 0.80f, backMidY, backZ - 0.03f, 0.045f, backH * 0.44f, 0.055f, br, bg, bb, 0.18f, SEC_INTERIOR);
        if (!omitHeadrest) {
            float hy = baseY + 0.06f + backH + 0.09f;
            addBox(out, cx - 0.06f, hy - 0.06f, backZ + 0.01f, 0.010f, 0.045f, 0.010f, 0.65f, 0.67f, 0.70f, 0.75f, SEC_INTERIOR);
            addBox(out, cx + 0.06f, hy - 0.06f, backZ + 0.01f, 0.010f, 0.045f, 0.010f, 0.65f, 0.67f, 0.70f, 0.75f, SEC_INTERIOR);
            addBox(out, cx, hy, backZ + 0.01f, 0.11f, 0.065f, 0.048f, r, g, b, 0.16f, SEC_INTERIOR);
        }
    }

    private static void addCylZ(List<Tri> out, float x0, float y0, float z0, float x1, float y1, float z1,
                                float rad, int segs, float r, float g, float b, float gloss, int sec) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs), a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0) * rad, s0 = (float) Math.sin(a0) * rad;
            float c1 = (float) Math.cos(a1) * rad, s1 = (float) Math.sin(a1) * rad;
            addQuad(out, x0 + c0, y0 + s0, z0, x0 + c1, y0 + s1, z0,
                    x1 + c1, y1 + s1, z1, x1 + c0, y1 + s0, z1, r, g, b, gloss, sec);
        }
    }

    private static void addCylY(List<Tri> out, float cx, float y0, float y1, float cz,
                                float rad, int segs, float r, float g, float b, float gloss, int sec) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs), a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0) * rad, s0 = (float) Math.sin(a0) * rad;
            float c1 = (float) Math.cos(a1) * rad, s1 = (float) Math.sin(a1) * rad;
            addQuad(out, cx + c0, y0, cz + s0, cx + c1, y0, cz + s1,
                    cx + c1, y1, cz + s1, cx + c0, y1, cz + s0, r, g, b, gloss, sec);
            addTriSimple(out, cx, y1, cz, cx + c0, y1, cz + s0, cx + c1, y1, cz + s1, r, g, b, gloss, sec);
        }
    }

    private static void addBox(List<Tri> out, float cx, float cy, float cz, float hx, float hy, float hz,
                               float r, float g, float b, float gloss, int sec) {
        float x0 = cx - hx, x1 = cx + hx, y0 = cy - hy, y1 = cy + hy, z0 = cz - hz, z1 = cz + hz;
        addQuad(out, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, gloss, sec);
        addQuad(out, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r, g, b, gloss, sec);
        addQuad(out, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, gloss, sec);
        addQuad(out, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, r, g, b, gloss, sec);
        addQuad(out, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, r, g, b, gloss, sec);
        addQuad(out, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, gloss, sec);
    }

    private static void addSmoothQuad(List<Tri> out,
                                      float x0, float y0, float z0, float nx0, float ny0, float nz0,
                                      float x1, float y1, float z1, float nx1, float ny1, float nz1,
                                      float x2, float y2, float z2, float nx2, float ny2, float nz2,
                                      float x3, float y3, float z3, float nx3, float ny3, float nz3,
                                      float r, float g, float b, float gloss, int sec) {
        addSmoothTri(out, x0, y0, z0, nx0, ny0, nz0, x1, y1, z1, nx1, ny1, nz1, x2, y2, z2, nx2, ny2, nz2,
                r, g, b, gloss, sec);
        addSmoothTri(out, x0, y0, z0, nx0, ny0, nz0, x2, y2, z2, nx2, ny2, nz2, x3, y3, z3, nx3, ny3, nz3,
                r, g, b, gloss, sec);
    }

    private static void addSmoothTri(List<Tri> out,
                                     float x0, float y0, float z0, float nx0, float ny0, float nz0,
                                     float x1, float y1, float z1, float nx1, float ny1, float nz1,
                                     float x2, float y2, float z2, float nx2, float ny2, float nz2,
                                     float r, float g, float b, float gloss, int sec) {
        Tri t = new Tri();
        t.x0 = x0; t.y0 = y0; t.z0 = z0; t.x1 = x1; t.y1 = y1; t.z1 = z1; t.x2 = x2; t.y2 = y2; t.z2 = z2;
        float l0 = (float) Math.sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0) + 1e-7f;
        float l1 = (float) Math.sqrt(nx1 * nx1 + ny1 * ny1 + nz1 * nz1) + 1e-7f;
        float l2 = (float) Math.sqrt(nx2 * nx2 + ny2 * ny2 + nz2 * nz2) + 1e-7f;
        t.nx0 = nx0 / l0; t.ny0 = ny0 / l0; t.nz0 = nz0 / l0;
        t.nx1 = nx1 / l1; t.ny1 = ny1 / l1; t.nz1 = nz1 / l1;
        t.nx2 = nx2 / l2; t.ny2 = ny2 / l2; t.nz2 = nz2 / l2;
        t.r = r; t.g = g; t.b = b; t.a = 1f; t.gloss = gloss; t.section = sec; t.region = REG_FIXED;
        t.meshName = ""; t.matName = "";
        out.add(t);
    }

    private static void addQuad(List<Tri> out,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float x2, float y2, float z2, float x3, float y3, float z3,
                                float r, float g, float b, float gloss, int sec) {
        addTriSimple(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b, gloss, sec);
        addTriSimple(out, x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b, gloss, sec);
    }

    private static void addTriSimple(List<Tri> out,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     float x2, float y2, float z2,
                                     float r, float g, float b, float gloss, int sec) {
        Tri t = new Tri();
        t.x0 = x0; t.y0 = y0; t.z0 = z0; t.x1 = x1; t.y1 = y1; t.z1 = z1; t.x2 = x2; t.y2 = y2; t.z2 = z2;
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0, bx = x2 - x0, by = y2 - y0, bz = z2 - z0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
        t.nx0 = t.nx1 = t.nx2 = nx / l; t.ny0 = t.ny1 = t.ny2 = ny / l; t.nz0 = t.nz1 = t.nz2 = nz / l;
        t.r = r; t.g = g; t.b = b; t.a = 1f; t.gloss = gloss; t.section = sec; t.region = REG_FIXED;
        t.meshName = ""; t.matName = "";
        out.add(t);
    }

    // =========================================================================
    // Garland-Heckbert Quadric Error Metric (QEM) Edge-Collapse Decimator
    // Preserves sharp automotive styling lines, boundary contours, and original
    // artist smooth vertex normals with zero "dented" wobble.
    // =========================================================================

    private static List<Tri> decimateQem(List<Tri> tris, int targetMax) {
        if (tris.size() <= targetMax) return tris;
        // Decimate per section proportionally so paint/trim/glass keep crisp proportions
        @SuppressWarnings("unchecked")
        List<Tri>[] bySec = new List[SECTION_COUNT];
        for (int s = 0; s < SECTION_COUNT; s++) bySec[s] = new ArrayList<>();
        for (Tri t : tris) bySec[t.section].add(t);

        List<Tri> result = new ArrayList<>(targetMax);
        int total = tris.size();
        for (int s = 0; s < SECTION_COUNT; s++) {
            List<Tri> list = bySec[s];
            if (list.isEmpty()) continue;
            // Give painted exterior shell and cockpit interior crisp high-detail budget weights
            double weight = (s == SEC_BODY_PAINT) ? 1.30 : (s == SEC_INTERIOR) ? 1.15 : 1.0;
            int secTarget = (int) Math.round(targetMax * ((double) list.size() / total) * weight);
            secTarget = Math.max(Math.min(list.size(), 200), Math.min(list.size(), secTarget));
            result.addAll(decimateSectionQem(list, secTarget));
        }
        return result;
    }

    private static List<Tri> decimateSectionQem(List<Tri> tris, int targetTris) {
        if (tris.size() <= targetTris) return tris;

        // 1. Weld coincident vertices (0.4 mm tolerance) while tracking original smooth normals
        float weldInv = 1f / 0.0004f;
        Map<Long, Integer> vertMap = new HashMap<>(tris.size() * 2);
        List<double[]> vPos = new ArrayList<>(tris.size());
        List<double[]> vQ = new ArrayList<>(tris.size());
        List<double[]> vNorm = new ArrayList<>(tris.size());
        int triN = tris.size();
        int[] tA = new int[triN], tB = new int[triN], tC = new int[triN];
        boolean[] tAlive = new boolean[triN];
        Arrays.fill(tAlive, true);

        for (int i = 0; i < triN; i++) {
            Tri t = tris.get(i);
            tA[i] = getOrAddVert(vertMap, vPos, vQ, vNorm, t.x0, t.y0, t.z0, t.nx0, t.ny0, t.nz0, weldInv);
            tB[i] = getOrAddVert(vertMap, vPos, vQ, vNorm, t.x1, t.y1, t.z1, t.nx1, t.ny1, t.nz1, weldInv);
            tC[i] = getOrAddVert(vertMap, vPos, vQ, vNorm, t.x2, t.y2, t.z2, t.nx2, t.ny2, t.nz2, weldInv);
            if (tA[i] == tB[i] || tB[i] == tC[i] || tA[i] == tC[i]) {
                tAlive[i] = false;
            }
        }
        int vertN = vPos.size();
        for (int i = 0; i < vertN; i++) {
            double[] vn = vNorm.get(i);
            double nl = Math.sqrt(vn[0] * vn[0] + vn[1] * vn[1] + vn[2] * vn[2]);
            if (nl > 1e-8) { vn[0] /= nl; vn[1] /= nl; vn[2] /= nl; }
        }
        int[] vParent = new int[vertN];
        for (int i = 0; i < vertN; i++) vParent[i] = i;

        @SuppressWarnings("unchecked")
        List<Integer>[] vTris = new List[vertN];
        for (int i = 0; i < vertN; i++) vTris[i] = new ArrayList<>(6);

        // 2. Accumulate face plane quadrics & detect open boundary edges
        Map<Long, Integer> edgeCounts = new HashMap<>(triN * 2);
        int aliveCount = 0;
        for (int i = 0; i < triN; i++) {
            if (!tAlive[i]) continue;
            aliveCount++;
            int a = tA[i], b = tB[i], c = tC[i];
            vTris[a].add(i); vTris[b].add(i); vTris[c].add(i);
            double[] pa = vPos.get(a), pb = vPos.get(b), pc = vPos.get(c);
            double ax = pb[0] - pa[0], ay = pb[1] - pa[1], az = pb[2] - pa[2];
            double bx = pc[0] - pa[0], by = pc[1] - pa[1], bz = pc[2] - pa[2];
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-10) { tAlive[i] = false; aliveCount--; continue; }
            nx /= len; ny /= len; nz /= len;
            double d = -(nx * pa[0] + ny * pa[1] + nz * pa[2]);
            double areaW = Math.max(1e-6, len * 0.5);
            addPlaneQuadric(vQ.get(a), nx, ny, nz, d, areaW);
            addPlaneQuadric(vQ.get(b), nx, ny, nz, d, areaW);
            addPlaneQuadric(vQ.get(c), nx, ny, nz, d, areaW);
            edgeCounts.merge(edgeKey(a, b), 1, Integer::sum);
            edgeCounts.merge(edgeKey(b, c), 1, Integer::sum);
            edgeCounts.merge(edgeKey(c, a), 1, Integer::sum);
        }

        // 3. Add strong boundary protection planes so bumper intakes, fender lips & seams never warp
        for (int i = 0; i < triN; i++) {
            if (!tAlive[i]) continue;
            int[] e = {tA[i], tB[i], tC[i]};
            double[] pa = vPos.get(e[0]), pb = vPos.get(e[1]), pc = vPos.get(e[2]);
            double ax = pb[0] - pa[0], ay = pb[1] - pa[1], az = pb[2] - pa[2];
            double bx = pc[0] - pa[0], by = pc[1] - pa[1], bz = pc[2] - pa[2];
            double fnx = ay * bz - az * by, fny = az * bx - ax * bz, fnz = ax * by - ay * bx;
            double fl = Math.sqrt(fnx * fnx + fny * fny + fnz * fnz) + 1e-10;
            fnx /= fl; fny /= fl; fnz /= fl;
            for (int k = 0; k < 3; k++) {
                int u = e[k], v = e[(k + 1) % 3];
                if (edgeCounts.getOrDefault(edgeKey(u, v), 0) == 1) {
                    double[] pu = vPos.get(u), pv = vPos.get(v);
                    double ex = pv[0] - pu[0], ey = pv[1] - pu[1], ez = pv[2] - pu[2];
                    double pnx = ey * fnz - ez * fny, pny = ez * fnx - ex * fnz, pnz = ex * fny - ey * fnx;
                    double pl = Math.sqrt(pnx * pnx + pny * pny + pnz * pnz);
                    if (pl > 1e-9) {
                        pnx /= pl; pny /= pl; pnz /= pl;
                        double pd = -(pnx * pu[0] + pny * pu[1] + pnz * pu[2]);
                        double bw = Math.sqrt(ex * ex + ey * ey + ez * ez) * 6.0;
                        addPlaneQuadric(vQ.get(u), pnx, pny, pnz, pd, bw);
                        addPlaneQuadric(vQ.get(v), pnx, pny, pnz, pd, bw);
                    }
                }
            }
        }

        // 4. Priority queue of edge collapses ordered by minimum quadric error
        int[] vVersion = new int[vertN];
        PriorityQueue<double[]> pq = new PriorityQueue<>(edgeCounts.size() + 16, Comparator.comparingDouble(a -> a[0]));
        for (long ek : edgeCounts.keySet()) {
            int u = (int) (ek >>> 32);
            int v = (int) (ek & 0xFFFFFFFFL);
            enqueueEdge(pq, u, v, vPos, vQ, vNorm, vVersion);
        }

        // 5. Iteratively collapse lowest-error edges while rejecting any normal flips
        while (aliveCount > targetTris && !pq.isEmpty()) {
            double[] item = pq.poll();
            int u = findRoot(vParent, (int) item[1]);
            int v = findRoot(vParent, (int) item[2]);
            if (u == v) continue;
            if ((int) item[3] != vVersion[u] || (int) item[4] != vVersion[v]) continue;

            double nx = item[5], ny = item[6], nz = item[7];
            // Check that collapsing u & v -> (nx, ny, nz) does not flip any adjacent triangle
            if (wouldFlip(u, v, nx, ny, nz, vTris, tAlive, tA, tB, tC, vParent, vPos)) continue;
            if (wouldFlip(v, u, nx, ny, nz, vTris, tAlive, tA, tB, tC, vParent, vPos)) continue;

            // Merge v into u
            vParent[v] = u;
            double[] pu = vPos.get(u);
            pu[0] = nx; pu[1] = ny; pu[2] = nz;
            double[] qu = vQ.get(u), qv = vQ.get(v);
            for (int k = 0; k < 10; k++) qu[k] += qv[k];
            vVersion[u]++;

            // Re-index incident triangles of v -> u and kill degenerate triangles
            Set<Integer> neighbors = new HashSet<>(16);
            for (int ti : vTris[v]) {
                if (!tAlive[ti]) continue;
                int a = findRoot(vParent, tA[ti]);
                int b = findRoot(vParent, tB[ti]);
                int c = findRoot(vParent, tC[ti]);
                tA[ti] = a; tB[ti] = b; tC[ti] = c;
                if (a == b || b == c || a == c) {
                    tAlive[ti] = false;
                    aliveCount--;
                } else {
                    vTris[u].add(ti);
                    if (a != u) neighbors.add(a);
                    if (b != u) neighbors.add(b);
                    if (c != u) neighbors.add(c);
                }
            }
            vTris[v].clear();
            for (int ti : vTris[u]) {
                if (!tAlive[ti]) continue;
                int a = findRoot(vParent, tA[ti]);
                int b = findRoot(vParent, tB[ti]);
                int c = findRoot(vParent, tC[ti]);
                tA[ti] = a; tB[ti] = b; tC[ti] = c;
                if (a == b || b == c || a == c) {
                    tAlive[ti] = false;
                    aliveCount--;
                } else {
                    if (a != u) neighbors.add(a);
                    if (b != u) neighbors.add(b);
                    if (c != u) neighbors.add(c);
                }
            }
            for (int nb : neighbors) {
                enqueueEdge(pq, u, nb, vPos, vQ, vNorm, vVersion);
            }
        }

        // 6. Emit surviving triangles with updated positions and preserved original artist normals!
        List<Tri> out = new ArrayList<>(aliveCount);
        for (int i = 0; i < triN; i++) {
            if (!tAlive[i]) continue;
            int a = findRoot(vParent, tA[i]);
            int b = findRoot(vParent, tB[i]);
            int c = findRoot(vParent, tC[i]);
            if (a == b || b == c || a == c) continue;
            double[] pa = vPos.get(a), pb = vPos.get(b), pc = vPos.get(c);
            Tri nt = tris.get(i).copy();
            nt.x0 = (float) pa[0]; nt.y0 = (float) pa[1]; nt.z0 = (float) pa[2];
            nt.x1 = (float) pb[0]; nt.y1 = (float) pb[1]; nt.z1 = (float) pb[2];
            nt.x2 = (float) pc[0]; nt.y2 = (float) pc[1]; nt.z2 = (float) pc[2];
            if (triArea(nt) < 1e-7f) continue;
            out.add(nt);
        }
        return out;
    }

    private static int getOrAddVert(Map<Long, Integer> map, List<double[]> vPos, List<double[]> vQ,
                                    List<double[]> vNorm, float x, float y, float z,
                                    float nx, float ny, float nz, float inv) {
        long gx = ((long) Math.round(x * inv) + 1048576L) & 0x1FFFFFL;
        long gy = ((long) Math.round(y * inv) + 1048576L) & 0x1FFFFFL;
        long gz = ((long) Math.round(z * inv) + 1048576L) & 0x1FFFFFL;
        long key = (gx << 42) | (gy << 21) | gz;
        Integer idx = map.get(key);
        if (idx != null) {
            double[] vn = vNorm.get(idx);
            vn[0] += nx; vn[1] += ny; vn[2] += nz;
            return idx;
        }
        int n = vPos.size();
        vPos.add(new double[]{x, y, z});
        vQ.add(new double[10]);
        vNorm.add(new double[]{nx, ny, nz});
        map.put(key, n);
        return n;
    }

    private static long edgeKey(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return (((long) lo) << 32) | (hi & 0xFFFFFFFFL);
    }

    private static int findRoot(int[] parent, int x) {
        while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x]; }
        return x;
    }

    private static void addPlaneQuadric(double[] q, double a, double b, double c, double d, double w) {
        q[0] += a * a * w; q[1] += a * b * w; q[2] += a * c * w; q[3] += a * d * w;
        q[4] += b * b * w; q[5] += b * c * w; q[6] += b * d * w;
        q[7] += c * c * w; q[8] += c * d * w;
        q[9] += d * d * w;
    }

    private static double evalQuadric(double[] q1, double[] q2, double x, double y, double z) {
        double q00 = q1[0] + q2[0], q01 = q1[1] + q2[1], q02 = q1[2] + q2[2], q03 = q1[3] + q2[3];
        double q11 = q1[4] + q2[4], q12 = q1[5] + q2[5], q13 = q1[6] + q2[6];
        double q22 = q1[7] + q2[7], q23 = q1[8] + q2[8], q33 = q1[9] + q2[9];
        double v = q00 * x * x + 2 * q01 * x * y + 2 * q02 * x * z + 2 * q03 * x
                + q11 * y * y + 2 * q12 * y * z + 2 * q13 * y
                + q22 * z * z + 2 * q23 * z + q33;
        return Math.max(0.0, v);
    }

    private static void enqueueEdge(PriorityQueue<double[]> pq, int u, int v,
                                    List<double[]> vPos, List<double[]> vQ, List<double[]> vNorm, int[] vVersion) {
        double[] pu = vPos.get(u), pv = vPos.get(v);
        double[] qu = vQ.get(u), qv = vQ.get(v);
        double mx = (pu[0] + pv[0]) * 0.5, my = (pu[1] + pv[1]) * 0.5, mz = (pu[2] + pv[2]) * 0.5;
        double eu = evalQuadric(qu, qv, pu[0], pu[1], pu[2]);
        double ev = evalQuadric(qu, qv, pv[0], pv[1], pv[2]);
        double em = evalQuadric(qu, qv, mx, my, mz);
        // Tiny length tie-breaker prefers collapsing microscopic sub-mm triangles first
        double dx = pv[0] - pu[0], dy = pv[1] - pu[1], dz = pv[2] - pu[2];
        double lenPen = (dx * dx + dy * dy + dz * dz) * 1e-6;
        // Normal-divergence crease penalty prevents collapsing across door seams & styling creases
        double[] nu = vNorm.get(u), nv = vNorm.get(v);
        double ndot = nu[0] * nv[0] + nu[1] * nv[1] + nu[2] * nv[2];
        double creasePen = ndot < 0.85 ? (0.85 - ndot) * 0.04 : 0.0;
        double bestE = em, bx = mx, by = my, bz = mz;
        if (eu < bestE) { bestE = eu; bx = pu[0]; by = pu[1]; bz = pu[2]; }
        if (ev < bestE) { bestE = ev; bx = pv[0]; by = pv[1]; bz = pv[2]; }
        pq.add(new double[]{bestE + lenPen + creasePen, u, v, vVersion[u], vVersion[v], bx, by, bz});
    }

    private static boolean wouldFlip(int moving, int other, double nx, double ny, double nz,
                                     List<Integer>[] vTris, boolean[] tAlive,
                                     int[] tA, int[] tB, int[] tC, int[] vParent, List<double[]> vPos) {
        for (int ti : vTris[moving]) {
            if (!tAlive[ti]) continue;
            int a = findRoot(vParent, tA[ti]);
            int b = findRoot(vParent, tB[ti]);
            int c = findRoot(vParent, tC[ti]);
            if (a == other || b == other || c == other) continue;
            double[] pa = vPos.get(a), pb = vPos.get(b), pc = vPos.get(c);
            double oax = pb[0] - pa[0], oay = pb[1] - pa[1], oaz = pb[2] - pa[2];
            double obx = pc[0] - pa[0], oby = pc[1] - pa[1], obz = pc[2] - pa[2];
            double onx = oay * obz - oaz * oby, ony = oaz * obx - oax * obz, onz = oax * oby - oay * obx;
            double ol = Math.sqrt(onx * onx + ony * ony + onz * onz);
            if (ol < 1e-10) continue;

            double[] na = (a == moving) ? new double[]{nx, ny, nz} : pa;
            double[] nb = (b == moving) ? new double[]{nx, ny, nz} : pb;
            double[] nc = (c == moving) ? new double[]{nx, ny, nz} : pc;
            double nax = nb[0] - na[0], nay = nb[1] - na[1], naz = nb[2] - na[2];
            double nbx = nc[0] - na[0], nby = nc[1] - na[1], nbz = nc[2] - na[2];
            double nnx = nay * nbz - naz * nby, nny = naz * nbx - nax * nbz, nnz = nax * nby - nay * nbx;
            double nl = Math.sqrt(nnx * nnx + nny * nny + nnz * nnz);
            if (nl < 1e-10) return true;
            double dot = (onx * nnx + ony * nny + onz * nnz) / (ol * nl);
            if (dot < 0.55) return true;
        }
        return false;
    }

    private static long cellKey(int bucket, float x, float y, float z, float inv) {
        long gx = ((long) Math.round(x * inv) + 1024L) & 0xFFFFL;
        long gy = ((long) Math.round(y * inv) + 1024L) & 0xFFFFL;
        long gz = ((long) Math.round(z * inv) + 1024L) & 0xFFFFL;
        return ((long) (bucket & 0xFFFF) << 48) | (gx << 32) | (gy << 16) | gz;
    }

    private static void addCell(Map<Long, double[]> map, long key, float x, float y, float z) {
        double[] a = map.get(key);
        if (a == null) { a = new double[4]; map.put(key, a); }
        a[0] += x; a[1] += y; a[2] += z; a[3] += 1.0;
    }

    private static List<Tri> subdivideLargePaintTris(List<Tri> tris, float maxEdge, int cap) {
        List<Tri> cur = tris;
        for (int pass = 0; pass < 2; pass++) {
            List<Tri> next = new ArrayList<>(cur.size());
            for (Tri t : cur) {
                if (t.section == SEC_BODY_PAINT && next.size() < cap) {
                    float e0 = dist3(t.x0, t.y0, t.z0, t.x1, t.y1, t.z1);
                    float e1 = dist3(t.x1, t.y1, t.z1, t.x2, t.y2, t.z2);
                    float e2 = dist3(t.x2, t.y2, t.z2, t.x0, t.y0, t.z0);
                    float em = Math.max(e0, Math.max(e1, e2));
                    if (em > maxEdge) {
                        if (e0 >= e1 && e0 >= e2) splitEdge(next, t, 0);
                        else if (e1 >= e0 && e1 >= e2) splitEdge(next, t, 1);
                        else splitEdge(next, t, 2);
                        continue;
                    }
                }
                next.add(t);
            }
            cur = next;
        }
        return cur;
    }

    private static void splitEdge(List<Tri> out, Tri t, int edge) {
        Tri a = t.copy(), b = t.copy();
        if (edge == 0) {
            float mx = (t.x0 + t.x1) * 0.5f, my = (t.y0 + t.y1) * 0.5f, mz = (t.z0 + t.z1) * 0.5f;
            float nx = t.nx0 + t.nx1, ny = t.ny0 + t.ny1, nz = t.nz0 + t.nz1;
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
            nx /= nl; ny /= nl; nz /= nl;
            a.x1 = mx; a.y1 = my; a.z1 = mz; a.nx1 = nx; a.ny1 = ny; a.nz1 = nz;
            b.x0 = mx; b.y0 = my; b.z0 = mz; b.nx0 = nx; b.ny0 = ny; b.nz0 = nz;
        } else if (edge == 1) {
            float mx = (t.x1 + t.x2) * 0.5f, my = (t.y1 + t.y2) * 0.5f, mz = (t.z1 + t.z2) * 0.5f;
            float nx = t.nx1 + t.nx2, ny = t.ny1 + t.ny2, nz = t.nz1 + t.nz2;
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
            nx /= nl; ny /= nl; nz /= nl;
            a.x2 = mx; a.y2 = my; a.z2 = mz; a.nx2 = nx; a.ny2 = ny; a.nz2 = nz;
            b.x1 = mx; b.y1 = my; b.z1 = mz; b.nx1 = nx; b.ny1 = ny; b.nz1 = nz;
        } else {
            float mx = (t.x2 + t.x0) * 0.5f, my = (t.y2 + t.y0) * 0.5f, mz = (t.z2 + t.z0) * 0.5f;
            float nx = t.nx2 + t.nx0, ny = t.ny2 + t.ny0, nz = t.nz2 + t.nz0;
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
            nx /= nl; ny /= nl; nz /= nl;
            a.x2 = mx; a.y2 = my; a.z2 = mz; a.nx2 = nx; a.ny2 = ny; a.nz2 = nz;
            b.x0 = mx; b.y0 = my; b.z0 = mz; b.nx0 = nx; b.ny0 = ny; b.nz0 = nz;
        }
        out.add(a); out.add(b);
    }

    private static void recomputeSmoothNormals(List<Tri> tris, float creaseDeg) {
        float cosCrease = (float) Math.cos(Math.toRadians(creaseDeg));
        int n = tris.size();
        float[] fnx = new float[n], fny = new float[n], fnz = new float[n], farea = new float[n];
        Map<Long, List<Integer>> vertToTris = new HashMap<>(n);
        float inv = 1f / 0.005f;
        for (int i = 0; i < n; i++) {
            Tri t = tris.get(i);
            float ax = t.x1 - t.x0, ay = t.y1 - t.y0, az = t.z1 - t.z0;
            float bx = t.x2 - t.x0, by = t.y2 - t.y0, bz = t.z2 - t.z0;
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-8f;
            fnx[i] = nx / l; fny[i] = ny / l; fnz[i] = nz / l; farea[i] = l * 0.5f;
            int bucket = t.section & 7;
            vertToTris.computeIfAbsent(cellKey(bucket, t.x0, t.y0, t.z0, inv), k -> new ArrayList<>(6)).add(i);
            vertToTris.computeIfAbsent(cellKey(bucket, t.x1, t.y1, t.z1, inv), k -> new ArrayList<>(6)).add(i);
            vertToTris.computeIfAbsent(cellKey(bucket, t.x2, t.y2, t.z2, inv), k -> new ArrayList<>(6)).add(i);
        }
        for (int i = 0; i < n; i++) {
            Tri t = tris.get(i);
            int bucket = t.section & 7;
            float[] n0 = avgCreaseNormal(vertToTris.get(cellKey(bucket, t.x0, t.y0, t.z0, inv)), fnx, fny, fnz, farea, fnx[i], fny[i], fnz[i], cosCrease);
            float[] n1 = avgCreaseNormal(vertToTris.get(cellKey(bucket, t.x1, t.y1, t.z1, inv)), fnx, fny, fnz, farea, fnx[i], fny[i], fnz[i], cosCrease);
            float[] n2 = avgCreaseNormal(vertToTris.get(cellKey(bucket, t.x2, t.y2, t.z2, inv)), fnx, fny, fnz, farea, fnx[i], fny[i], fnz[i], cosCrease);
            t.nx0 = n0[0]; t.ny0 = n0[1]; t.nz0 = n0[2];
            t.nx1 = n1[0]; t.ny1 = n1[1]; t.nz1 = n1[2];
            t.nx2 = n2[0]; t.ny2 = n2[1]; t.nz2 = n2[2];
        }
    }

    private static float[] avgCreaseNormal(List<Integer> list, float[] fnx, float[] fny, float[] fnz, float[] farea,
                                           float rx, float ry, float rz, float cosCrease) {
        float sx = rx * 0.001f, sy = ry * 0.001f, sz = rz * 0.001f;
        if (list != null) {
            for (int idx : list) {
                if (rx * fnx[idx] + ry * fny[idx] + rz * fnz[idx] >= cosCrease) {
                    float w = farea[idx];
                    sx += fnx[idx] * w; sy += fny[idx] * w; sz += fnz[idx] * w;
                }
            }
        }
        float l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz) + 1e-8f;
        return new float[]{sx / l, sy / l, sz / l};
    }

    // =========================================================================
    // Compact Binary .ivmesh Writer
    // =========================================================================

    private static void writeIvMesh(Path outPath, float[] bb, float[] wheelAnchors, List<Tri>[] sections) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(512 * 1024);
        putIntLE(baos, MAGIC);
        for (float f : bb) putFloatLE(baos, f);
        for (float f : wheelAnchors) putFloatLE(baos, f);
        putIntLE(baos, SECTION_COUNT);
        for (int s = 0; s < SECTION_COUNT; s++) {
            List<Tri> list = sections[s];
            putIntLE(baos, list.size());
            for (Tri t : list) baos.write(t.region & 0xFF);
            for (Tri t : list) {
                writeVert(baos, t.x0, t.y0, t.z0, t.nx0, t.ny0, t.nz0, t.r, t.g, t.b, t.a, t.gloss);
                writeVert(baos, t.x1, t.y1, t.z1, t.nx1, t.ny1, t.nz1, t.r, t.g, t.b, t.a, t.gloss);
                writeVert(baos, t.x2, t.y2, t.z2, t.nx2, t.ny2, t.nz2, t.r, t.g, t.b, t.a, t.gloss);
            }
        }
        Files.write(outPath, baos.toByteArray());
    }

    private static void writeVert(ByteArrayOutputStream out, float x, float y, float z,
                                  float nx, float ny, float nz,
                                  float r, float g, float b, float a, float gloss) {
        putShortLE(out, (short) Math.max(-32767, Math.min(32767, Math.round(x * 2000f))));
        putShortLE(out, (short) Math.max(-32767, Math.min(32767, Math.round(y * 2000f))));
        putShortLE(out, (short) Math.max(-32767, Math.min(32767, Math.round(z * 2000f))));
        out.write((byte) Math.max(-127, Math.min(127, Math.round(nx * 127f))) & 0xFF);
        out.write((byte) Math.max(-127, Math.min(127, Math.round(ny * 127f))) & 0xFF);
        out.write((byte) Math.max(-127, Math.min(127, Math.round(nz * 127f))) & 0xFF);
        out.write(Math.max(0, Math.min(255, Math.round(r * 255f))));
        out.write(Math.max(0, Math.min(255, Math.round(g * 255f))));
        out.write(Math.max(0, Math.min(255, Math.round(b * 255f))));
        out.write(Math.max(0, Math.min(255, Math.round(a * 255f))));
        int gb = gloss > 1.5f ? 255 : Math.max(0, Math.min(200, Math.round(gloss * 200f)));
        out.write(gb);
    }

    // =========================================================================
    // Studio Garage Thumbnail Software Renderer (2x2 Supersampled)
    // =========================================================================

    private static void renderStudioThumbnail(Path outPng, List<Tri>[] sections, float[] wheelAnchors,
                                              float paintR, float paintG, float paintB,
                                              float carW, float carH, float carL) throws Exception {
        int outW = 480, outH = 280;
        int w = outW * 2, h = outH * 2;
        float[] fbR = new float[w * h], fbG = new float[w * h], fbB = new float[w * h];
        float[] zBuf = new float[w * h];
        Arrays.fill(zBuf, 1e9f);

        // Rich dark-studio cyclorama backdrop
        for (int y = 0; y < h; y++) {
            float vy = y / (float) (h - 1);
            for (int x = 0; x < w; x++) {
                float vx = (x / (float) (w - 1)) - 0.5f;
                float rad = (float) Math.sqrt(vx * vx * 1.3f + (vy - 0.44f) * (vy - 0.44f));
                float spot = clamp01(1f - rad * 1.25f);
                float floorMix = smoothstep(0.58f, 0.72f, vy);
                float bgR = (0.045f + 0.085f * spot) * (1f - 0.25f * floorMix);
                float bgG = (0.058f + 0.102f * spot) * (1f - 0.22f * floorMix);
                float bgB = (0.082f + 0.130f * spot) * (1f - 0.18f * floorMix);
                int idx = y * w + x;
                fbR[idx] = bgR; fbG[idx] = bgG; fbB[idx] = bgB;
            }
        }

        // Well-framed BeamNG 3/4 studio camera
        float dist = Math.max(5.25f, carL * 1.28f);
        float camX = -dist * 0.65f;
        float camY = carH * 0.85f + 0.40f;
        float camZ = -dist * 0.79f;
        float tgtX = 0.05f, tgtY = carH * 0.42f, tgtZ = 0.08f;
        float[] view = lookAt(camX, camY, camZ, tgtX, tgtY, tgtZ);
        float[] proj = perspective(34f, (float) w / h, 0.15f, 50f);
        float[] vp = mul4(proj, view);

        // Soft floor contact shadow
        float shX = carW * 0.60f, shZ = carL * 0.55f;
        for (int y = h / 2; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float ndcX = (x + 0.5f) / w * 2f - 1f;
                float ndcY = 1f - (y + 0.5f) / h * 2f;
                float[] rd = unprojectRay(ndcX, ndcY, 34f, (float) w / h, view);
                if (rd[1] < -1e-4f) {
                    float t = -camY / rd[1];
                    if (t > 0.2f && t < 30f) {
                        float wx = camX + rd[0] * t, wz = camZ + rd[2] * t;
                        float dx = Math.abs(wx) / shX, dz = Math.abs(wz) / shZ;
                        float ell = (float) Math.sqrt(dx * dx + dz * dz);
                        if (ell < 1.38f) {
                            float sh = (1f - smoothstep(0.60f, 1.38f, ell)) * 0.78f;
                            int idx = y * w + x;
                            fbR[idx] *= (1f - sh); fbG[idx] *= (1f - sh); fbB[idx] *= (1f - sh);
                        }
                    }
                }
            }
        }

        List<Tri> opaque = new ArrayList<>();
        List<Tri> trans = new ArrayList<>();
        for (int s = 0; s < SECTION_COUNT; s++) {
            if (s == SEC_WHEEL || s == SEC_STEERING_WHEEL) continue;
            for (Tri t : sections[s]) {
                Tri c = t.copy();
                if (s == SEC_BODY_PAINT) { c.r *= paintR; c.g *= paintG; c.b *= paintB; }
                if (s == SEC_GLASS) trans.add(c);
                else opaque.add(c);
            }
        }
        float tx = wheelAnchors[0], fz = wheelAnchors[1], rz = wheelAnchors[2], wr = 0.36f;
        float[][] wPos = {{-tx, wr, fz, 1f}, {tx, wr, fz, -1f}, {-tx, wr, rz, 1f}, {tx, wr, rz, -1f}};
        for (float[] wp : wPos) {
            float sx = wp[3];
            for (Tri t : sections[SEC_WHEEL]) {
                Tri c = t.copy();
                c.x0 = c.x0 * sx + wp[0]; c.y0 += wp[1]; c.z0 += wp[2];
                c.x1 = c.x1 * sx + wp[0]; c.y1 += wp[1]; c.z1 += wp[2];
                c.x2 = c.x2 * sx + wp[0]; c.y2 += wp[1]; c.z2 += wp[2];
                c.nx0 *= sx; c.nx1 *= sx; c.nx2 *= sx;
                if (sx < 0f) {
                    float tx1 = c.x1, ty1 = c.y1, tz1 = c.z1, tnx1 = c.nx1, tny1 = c.ny1, tnz1 = c.nz1;
                    c.x1 = c.x2; c.y1 = c.y2; c.z1 = c.z2; c.nx1 = c.nx2; c.ny1 = c.ny2; c.nz1 = c.nz2;
                    c.x2 = tx1; c.y2 = ty1; c.z2 = tz1; c.nx2 = tnx1; c.ny2 = tny1; c.nz2 = tnz1;
                }
                opaque.add(c);
            }
        }

        for (Tri t : opaque) rasterizeTri(t, vp, camX, camY, camZ, w, h, fbR, fbG, fbB, zBuf, false);
        for (Tri t : trans) rasterizeTri(t, vp, camX, camY, camZ, w, h, fbR, fbG, fbB, zBuf, true);

        BufferedImage img = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < outH; y++) {
            for (int x = 0; x < outW; x++) {
                float r = 0, g = 0, b = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int idx = (y * 2 + dy) * w + (x * 2 + dx);
                        r += fbR[idx]; g += fbG[idx]; b += fbB[idx];
                    }
                }
                r = aces(r * 0.25f); g = aces(g * 0.25f); b = aces(b * 0.25f);
                int ir = Math.max(0, Math.min(255, Math.round(clamp01(r) * 255f)));
                int ig = Math.max(0, Math.min(255, Math.round(clamp01(g) * 255f)));
                int ib = Math.max(0, Math.min(255, Math.round(clamp01(b) * 255f)));
                img.setRGB(x, y, (ir << 16) | (ig << 8) | ib);
            }
        }
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static float aces(float x) {
        float a = 2.51f, b = 0.03f, c = 2.43f, d = 0.59f, e = 0.14f;
        return clamp01((x * (a * x + b)) / (x * (c * x + d) + e));
    }

    private static void rasterizeTri(Tri t, float[] vp, float camX, float camY, float camZ,
                                     int w, int h, float[] fbR, float[] fbG, float[] fbB, float[] zBuf, boolean blend) {
        float[] c0 = mulVec4(vp, t.x0, t.y0, t.z0);
        float[] c1 = mulVec4(vp, t.x1, t.y1, t.z1);
        float[] c2 = mulVec4(vp, t.x2, t.y2, t.z2);
        if (c0[3] <= 0.1f || c1[3] <= 0.1f || c2[3] <= 0.1f) return;
        float sx0 = (c0[0] / c0[3] * 0.5f + 0.5f) * w, sy0 = (0.5f - c0[1] / c0[3] * 0.5f) * h, sz0 = c0[2] / c0[3];
        float sx1 = (c1[0] / c1[3] * 0.5f + 0.5f) * w, sy1 = (0.5f - c1[1] / c1[3] * 0.5f) * h, sz1 = c1[2] / c1[3];
        float sx2 = (c2[0] / c2[3] * 0.5f + 0.5f) * w, sy2 = (0.5f - c2[1] / c2[3] * 0.5f) * h, sz2 = c2[2] / c2[3];

        float area = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0);
        if (Math.abs(area) < 0.05f) return;
        float invArea = 1f / area;

        int minX = Math.max(0, (int) Math.floor(Math.min(sx0, Math.min(sx1, sx2))));
        int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(sx0, Math.max(sx1, sx2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(sy0, Math.min(sy1, sy2))));
        int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(sy0, Math.max(sy1, sy2))));

        float lx = -0.50f, ly = 0.76f, lz = -0.42f;
        float rx = 0.66f, ry = 0.42f, rz = 0.62f;

        for (int py = minY; py <= maxY; py++) {
            float y = py + 0.5f;
            for (int px = minX; px <= maxX; px++) {
                float x = px + 0.5f;
                float w0 = ((sx1 - x) * (sy2 - y) - (sy1 - y) * (sx2 - x)) * invArea;
                float w1 = ((sx2 - x) * (sy0 - y) - (sy2 - y) * (sx0 - x)) * invArea;
                float w2 = 1f - w0 - w1;
                if (w0 < 0f || w1 < 0f || w2 < 0f) continue;

                float z = w0 * sz0 + w1 * sz1 + w2 * sz2;
                int idx = py * w + px;
                if (z >= zBuf[idx]) continue;

                float wx = w0 * t.x0 + w1 * t.x1 + w2 * t.x2;
                float wy = w0 * t.y0 + w1 * t.y1 + w2 * t.y2;
                float wz = w0 * t.z0 + w1 * t.z1 + w2 * t.z2;
                float nx = w0 * t.nx0 + w1 * t.nx1 + w2 * t.nx2;
                float ny = w0 * t.ny0 + w1 * t.ny1 + w2 * t.ny2;
                float nz = w0 * t.nz0 + w1 * t.nz1 + w2 * t.nz2;
                float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
                nx /= nl; ny /= nl; nz /= nl;

                float vx = camX - wx, vy = camY - wy, vz = camZ - wz;
                float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6f;
                vx /= vl; vy /= vl; vz /= vl;
                if (nx * vx + ny * vy + nz * vz < 0f) { nx = -nx; ny = -ny; nz = -nz; }

                float diff = Math.max(0f, nx * lx + ny * ly + nz * lz);
                float rim = Math.max(0f, nx * rx + ny * ry + nz * rz);
                float hx = vx + lx, hy = vy + ly, hz = vz + lz;
                float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz) + 1e-6f;
                float ndh = Math.max(0f, (nx * hx + ny * hy + nz * hz) / hl);
                float gloss = t.gloss > 1.5f ? 0.12f : clamp01(t.gloss);
                float spec = (float) Math.pow(ndh, 14f + gloss * 58f) * gloss * 0.65f;
                float fres = (float) Math.pow(1f - Math.max(0f, nx * vx + ny * vy + nz * vz), 3.4f) * gloss * 0.28f;
                float skyHemi = 0.22f + 0.30f * (ny * 0.5f + 0.5f);

                float lr, lg, lb;
                if (t.gloss > 1.5f) {
                    lr = t.r * 1.1f; lg = t.g * 1.1f; lb = t.b * 1.1f;
                } else {
                    float light = skyHemi + diff * 0.72f + rim * 0.24f;
                    lr = t.r * light + spec * 0.98f + fres * 0.58f;
                    lg = t.g * light + spec * 0.97f + fres * 0.66f;
                    lb = t.b * light + spec * 0.95f + fres * 0.80f;
                }
                if (blend) {
                    float a = t.a;
                    fbR[idx] = fbR[idx] * (1f - a) + lr * a;
                    fbG[idx] = fbG[idx] * (1f - a) + lg * a;
                    fbB[idx] = fbB[idx] * (1f - a) + lb * a;
                } else {
                    zBuf[idx] = z;
                    fbR[idx] = lr; fbG[idx] = lg; fbB[idx] = lb;
                }
            }
        }
    }

    // =========================================================================
    // Pure Java Port of zeux/meshoptimizer (MIT) Decoders for EXT_meshopt_compression
    // =========================================================================

    static final class MeshoptDecoder {
        private static final int[] BITS_V0 = {0, 2, 4, 8};
        private static final int[] BITS_V1 = {0, 1, 2, 4, 8};

        static int decodeVertexBuffer(byte[] dst, int vertexCount, int vertexSize, byte[] src, int srcOff, int srcLen) {
            if (srcLen < 1) return -2;
            int header = src[srcOff] & 0xFF;
            if ((header & 0xF0) != 0xA0) return -1;
            int version = header & 0x0F;
            if (version > 1) return -1;
            int tailSize = vertexSize + (version == 0 ? 0 : vertexSize / 4);
            int tailMin = version == 0 ? 32 : 24;
            int tailPad = Math.max(tailSize, tailMin);
            if (srcLen - 1 < tailPad) return -2;

            int dataPos = srcOff + 1;
            int dataEnd = srcOff + srcLen;
            int tailPos = dataEnd - tailSize;

            byte[] lastVertex = new byte[256];
            System.arraycopy(src, tailPos, lastVertex, 0, vertexSize);
            int channelsPos = version == 0 ? -1 : tailPos + vertexSize;

            int blockSizeMax = Math.min(256, (8192 / vertexSize) & ~15);
            byte[] buffer = new byte[256 * 4];
            byte[] transposed = new byte[8192];

            int vertexOff = 0;
            while (vertexOff < vertexCount) {
                int blockCount = Math.min(blockSizeMax, vertexCount - vertexOff);
                int aligned = (blockCount + 15) & ~15;
                int ctrlSize = version == 0 ? 0 : vertexSize / 4;
                if (dataEnd - dataPos < ctrlSize) return -2;
                int ctrlPos = dataPos;
                dataPos += ctrlSize;

                for (int k = 0; k < vertexSize; k += 4) {
                    int ctrlByte = version == 0 ? 0 : (src[ctrlPos + k / 4] & 0xFF);
                    for (int j = 0; j < 4; j++) {
                        int ctrl = (ctrlByte >>> (j * 2)) & 3;
                        int bufBase = j * blockCount;
                        if (ctrl == 3) {
                            if (dataEnd - dataPos < blockCount) return -2;
                            System.arraycopy(src, dataPos, buffer, bufBase, blockCount);
                            dataPos += blockCount;
                        } else if (ctrl == 2) {
                            Arrays.fill(buffer, bufBase, bufBase + blockCount, (byte) 0);
                        } else {
                            byte[] tmp = new byte[aligned];
                            dataPos = decodeBytes(src, dataPos, dataEnd, tmp, aligned,
                                    version == 0 ? BITS_V0 : BITS_V1, version == 0 ? 0 : ctrl);
                            if (dataPos < 0) return -2;
                            System.arraycopy(tmp, 0, buffer, bufBase, blockCount);
                        }
                    }

                    int channel = version == 0 ? 0 : (src[channelsPos + k / 4] & 0xFF);
                    int mode = channel & 3;
                    if (mode == 0) {
                        decodeDeltas1(buffer, transposed, k, blockCount, vertexSize, lastVertex, k);
                    } else if (mode == 1) {
                        decodeDeltas2(buffer, transposed, k, blockCount, vertexSize, lastVertex, k);
                    } else if (mode == 2) {
                        int rot = (32 - (channel >>> 4)) & 31;
                        decodeDeltas4Xor(buffer, transposed, k, blockCount, vertexSize, lastVertex, k, rot);
                    } else return -1;
                }
                System.arraycopy(transposed, 0, dst, vertexOff * vertexSize, blockCount * vertexSize);
                System.arraycopy(transposed, (blockCount - 1) * vertexSize, lastVertex, 0, vertexSize);
                vertexOff += blockCount;
            }
            return (dataEnd - dataPos == tailPad) ? 0 : -3;
        }

        private static int decodeBytes(byte[] src, int pos, int end, byte[] dst, int size, int[] bitsTable, int tableOff) {
            int headerSize = (size / 16 + 3) / 4;
            if (end - pos < headerSize) return -1;
            int headerPos = pos;
            pos += headerSize;
            for (int i = 0; i < size; i += 16) {
                int hOff = i / 16;
                int bitsk = ((src[headerPos + hOff / 4] & 0xFF) >>> ((hOff % 4) * 2)) & 3;
                int bits = bitsTable[tableOff + bitsk];
                if (bits == 0) {
                    Arrays.fill(dst, i, i + 16, (byte) 0);
                } else if (bits == 8) {
                    System.arraycopy(src, pos, dst, i, 16);
                    pos += 16;
                } else if (bits == 1) {
                    int dataVar = pos + 2;
                    for (int g = 0; g < 2; g++) {
                        int b = src[pos++] & 0xFF;
                        int rev = Integer.reverse(b) >>> 24;
                        for (int s = 0; s < 8; s++) {
                            int enc = (rev >>> (7 - s)) & 1;
                            if (enc == 1) dst[i + g * 8 + s] = src[dataVar++];
                            else dst[i + g * 8 + s] = 0;
                        }
                    }
                    pos = dataVar;
                } else if (bits == 2) {
                    int dataVar = pos + 4;
                    for (int g = 0; g < 4; g++) {
                        int b = src[pos++] & 0xFF;
                        for (int s = 0; s < 4; s++) {
                            int enc = (b >>> (6 - s * 2)) & 3;
                            if (enc == 3) dst[i + g * 4 + s] = src[dataVar++];
                            else dst[i + g * 4 + s] = (byte) enc;
                        }
                    }
                    pos = dataVar;
                } else if (bits == 4) {
                    int dataVar = pos + 8;
                    for (int g = 0; g < 8; g++) {
                        int b = src[pos++] & 0xFF;
                        int e0 = (b >>> 4) & 15, e1 = b & 15;
                        dst[i + g * 2] = e0 == 15 ? src[dataVar++] : (byte) e0;
                        dst[i + g * 2 + 1] = e1 == 15 ? src[dataVar++] : (byte) e1;
                    }
                    pos = dataVar;
                }
            }
            return pos;
        }

        private static void decodeDeltas1(byte[] buf, byte[] out, int outK, int count, int stride, byte[] last, int lastK) {
            for (int c = 0; c < 4; c++) {
                int p = last[lastK + c] & 0xFF;
                int bufOff = c * count;
                int vOff = outK + c;
                for (int i = 0; i < count; i++) {
                    int v = buf[bufOff + i] & 0xFF;
                    int d = (-(v & 1)) ^ (v >>> 1);
                    p = (p + d) & 0xFF;
                    out[vOff] = (byte) p;
                    vOff += stride;
                }
            }
        }

        private static void decodeDeltas2(byte[] buf, byte[] out, int outK, int count, int stride, byte[] last, int lastK) {
            for (int c = 0; c < 4; c += 2) {
                int p = (last[lastK + c] & 0xFF) | ((last[lastK + c + 1] & 0xFF) << 8);
                int b0 = c * count, b1 = (c + 1) * count;
                int vOff = outK + c;
                for (int i = 0; i < count; i++) {
                    int v = (buf[b0 + i] & 0xFF) | ((buf[b1 + i] & 0xFF) << 8);
                    int d = (-(v & 1)) ^ (v >>> 1);
                    p = (p + d) & 0xFFFF;
                    out[vOff] = (byte) (p & 0xFF);
                    out[vOff + 1] = (byte) ((p >>> 8) & 0xFF);
                    vOff += stride;
                }
            }
        }

        private static void decodeDeltas4Xor(byte[] buf, byte[] out, int outK, int count, int stride, byte[] last, int lastK, int rot) {
            int p = (last[lastK] & 0xFF) | ((last[lastK + 1] & 0xFF) << 8)
                    | ((last[lastK + 2] & 0xFF) << 16) | ((last[lastK + 3] & 0xFF) << 24);
            int vOff = outK;
            for (int i = 0; i < count; i++) {
                int v = (buf[i] & 0xFF) | ((buf[count + i] & 0xFF) << 8)
                        | ((buf[2 * count + i] & 0xFF) << 16) | ((buf[3 * count + i] & 0xFF) << 24);
                int r = rot == 0 ? v : ((v << rot) | (v >>> (32 - rot)));
                p = r ^ p;
                out[vOff] = (byte) (p & 0xFF);
                out[vOff + 1] = (byte) ((p >>> 8) & 0xFF);
                out[vOff + 2] = (byte) ((p >>> 16) & 0xFF);
                out[vOff + 3] = (byte) ((p >>> 24) & 0xFF);
                vOff += stride;
            }
        }

        static void decodeFilterOct(byte[] buf, int count, int stride) {
            if (stride == 4) {
                for (int i = 0; i < count; i++) {
                    int base = i * 4;
                    float x = buf[base];
                    float y = buf[base + 1];
                    float z = buf[base + 2] - Math.abs(x) - Math.abs(y);
                    float t = z >= 0f ? 0f : z;
                    x += x >= 0f ? t : -t;
                    y += y >= 0f ? t : -t;
                    float l = (float) Math.sqrt(x * x + y * y + z * z) + 1e-8f;
                    float s = 127f / l;
                    buf[base] = (byte) Math.round(x * s);
                    buf[base + 1] = (byte) Math.round(y * s);
                    buf[base + 2] = (byte) Math.round(z * s);
                }
            } else if (stride == 8) {
                ByteBuffer bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN);
                for (int i = 0; i < count; i++) {
                    int base = i * 8;
                    float x = bb.getShort(base);
                    float y = bb.getShort(base + 2);
                    float z = bb.getShort(base + 4) - Math.abs(x) - Math.abs(y);
                    float t = z >= 0f ? 0f : z;
                    x += x >= 0f ? t : -t;
                    y += y >= 0f ? t : -t;
                    float l = (float) Math.sqrt(x * x + y * y + z * z) + 1e-8f;
                    float s = 32767f / l;
                    bb.putShort(base, (short) Math.round(x * s));
                    bb.putShort(base + 2, (short) Math.round(y * s));
                    bb.putShort(base + 4, (short) Math.round(z * s));
                }
            }
        }

        static int decodeIndexBuffer(byte[] dst, int indexCount, int indexSize, byte[] src, int srcOff, int srcLen) {
            if (srcLen < 1 + indexCount / 3 + 16) return -2;
            int header = src[srcOff] & 0xFF;
            if ((header & 0xF0) != 0xE0) return -1;
            int version = header & 0x0F;
            if (version > 1) return -1;

            int[][] edgeFifo = new int[16][2];
            for (int[] e : edgeFifo) { e[0] = -1; e[1] = -1; }
            int[] vertFifo = new int[16];
            Arrays.fill(vertFifo, -1);
            int edgeOff = 0, vertOff = 0;
            int next = 0, last = 0;
            int fecmax = version >= 1 ? 13 : 15;

            int codePos = srcOff + 1;
            int codeEnd = codePos + indexCount / 3;
            int[] dataPos = {codeEnd};
            int dataSafeEnd = srcOff + srcLen - 16;
            int tablePos = dataSafeEnd;
            int dstPos = 0;

            while (codePos < codeEnd) {
                int codetri = src[codePos++] & 0xFF;
                if (codetri < 0xF0) {
                    int fe = codetri >>> 4;
                    int ei = (edgeOff - 1 - fe) & 15;
                    int a = edgeFifo[ei][0], b = edgeFifo[ei][1], c;
                    int fec = codetri & 15;
                    if (fec < fecmax) {
                        int cf = vertFifo[(vertOff - 1 - fec) & 15];
                        c = (fec == 0) ? next : cf;
                        int fec0 = (fec == 0) ? 1 : 0;
                        next += fec0;
                        vertFifo[vertOff] = c;
                        vertOff = (vertOff + fec0) & 15;
                    } else {
                        if (dataPos[0] > dataSafeEnd) return -2;
                        last = c = (fec != 15) ? (last + (fec * 2 - 27)) : decodeIdx(src, dataPos, last);
                        vertFifo[vertOff] = c;
                        vertOff = (vertOff + 1) & 15;
                    }
                    edgeFifo[edgeOff][0] = c; edgeFifo[edgeOff][1] = b; edgeOff = (edgeOff + 1) & 15;
                    edgeFifo[edgeOff][0] = a; edgeFifo[edgeOff][1] = c; edgeOff = (edgeOff + 1) & 15;
                    dstPos = writeTriIdx(dst, dstPos, indexSize, a, b, c);
                } else if (codetri < 0xFE) {
                    int codeaux = src[tablePos + (codetri & 15)] & 0xFF;
                    int feb = codeaux >>> 4, fec = codeaux & 15;
                    int a = next++;
                    int bf = vertFifo[(vertOff - feb) & 15];
                    int b = (feb == 0) ? next : bf;
                    int feb0 = (feb == 0) ? 1 : 0; next += feb0;
                    int cf = vertFifo[(vertOff - fec) & 15];
                    int c = (fec == 0) ? next : cf;
                    int fec0 = (fec == 0) ? 1 : 0; next += fec0;
                    dstPos = writeTriIdx(dst, dstPos, indexSize, a, b, c);
                    vertFifo[vertOff] = a; vertOff = (vertOff + 1) & 15;
                    vertFifo[vertOff] = b; vertOff = (vertOff + feb0) & 15;
                    vertFifo[vertOff] = c; vertOff = (vertOff + fec0) & 15;
                    edgeFifo[edgeOff][0] = b; edgeFifo[edgeOff][1] = a; edgeOff = (edgeOff + 1) & 15;
                    edgeFifo[edgeOff][0] = c; edgeFifo[edgeOff][1] = b; edgeOff = (edgeOff + 1) & 15;
                    edgeFifo[edgeOff][0] = a; edgeFifo[edgeOff][1] = c; edgeOff = (edgeOff + 1) & 15;
                } else {
                    if (dataPos[0] > dataSafeEnd) return -2;
                    int codeaux = src[dataPos[0]++] & 0xFF;
                    int fea = codetri == 0xFE ? 0 : 15;
                    int feb = codeaux >>> 4, fec = codeaux & 15;
                    if (codeaux == 0) next = 0;
                    int a = (fea == 0) ? next++ : 0;
                    int b = (feb == 0) ? next++ : vertFifo[(vertOff - feb) & 15];
                    int c = (fec == 0) ? next++ : vertFifo[(vertOff - fec) & 15];
                    if (fea == 15) last = a = decodeIdx(src, dataPos, last);
                    if (feb == 15) last = b = decodeIdx(src, dataPos, last);
                    if (fec == 15) last = c = decodeIdx(src, dataPos, last);
                    dstPos = writeTriIdx(dst, dstPos, indexSize, a, b, c);
                    vertFifo[vertOff] = a; vertOff = (vertOff + 1) & 15;
                    vertFifo[vertOff] = b; vertOff = (vertOff + ((feb == 0 || feb == 15) ? 1 : 0)) & 15;
                    vertFifo[vertOff] = c; vertOff = (vertOff + ((fec == 0 || fec == 15) ? 1 : 0)) & 15;
                    edgeFifo[edgeOff][0] = b; edgeFifo[edgeOff][1] = a; edgeOff = (edgeOff + 1) & 15;
                    edgeFifo[edgeOff][0] = c; edgeFifo[edgeOff][1] = b; edgeOff = (edgeOff + 1) & 15;
                    edgeFifo[edgeOff][0] = a; edgeFifo[edgeOff][1] = c; edgeOff = (edgeOff + 1) & 15;
                }
            }
            return dataPos[0] == dataSafeEnd ? 0 : -3;
        }

        static int decodeIndexSequence(byte[] dst, int count, int indexSize, byte[] src, int srcOff, int srcLen) {
            if (srcLen < 5) return -2;
            int[] dataPos = {srcOff + 1};
            int[] last = {0, 0};
            int dstPos = 0;
            for (int i = 0; i < count; i++) {
                int v = decodeVByte(src, dataPos);
                int idx = v & 1;
                v >>>= 1;
                int d = (v >>> 1) ^ (-(v & 1));
                last[idx] += d;
                int val = last[idx];
                if (indexSize == 2) { dst[dstPos++] = (byte) val; dst[dstPos++] = (byte) (val >>> 8); }
                else { dst[dstPos++] = (byte) val; dst[dstPos++] = (byte) (val >>> 8); dst[dstPos++] = (byte) (val >>> 16); dst[dstPos++] = (byte) (val >>> 24); }
            }
            return 0;
        }

        private static int decodeVByte(byte[] src, int[] pos) {
            int lead = src[pos[0]++] & 0xFF;
            if (lead < 128) return lead;
            int res = lead & 127, shift = 7;
            for (int i = 0; i < 4; i++) {
                int g = src[pos[0]++] & 0xFF;
                res |= (g & 127) << shift;
                shift += 7;
                if (g < 128) break;
            }
            return res;
        }

        private static int decodeIdx(byte[] src, int[] pos, int last) {
            int v = decodeVByte(src, pos);
            int d = (v >>> 1) ^ (-(v & 1));
            return last + d;
        }

        private static int writeTriIdx(byte[] dst, int pos, int size, int a, int b, int c) {
            if (size == 2) {
                dst[pos++] = (byte) a; dst[pos++] = (byte) (a >>> 8);
                dst[pos++] = (byte) b; dst[pos++] = (byte) (b >>> 8);
                dst[pos++] = (byte) c; dst[pos++] = (byte) (c >>> 8);
            } else {
                dst[pos++] = (byte) a; dst[pos++] = (byte) (a >>> 8); dst[pos++] = (byte) (a >>> 16); dst[pos++] = (byte) (a >>> 24);
                dst[pos++] = (byte) b; dst[pos++] = (byte) (b >>> 8); dst[pos++] = (byte) (b >>> 16); dst[pos++] = (byte) (b >>> 24);
                dst[pos++] = (byte) c; dst[pos++] = (byte) (c >>> 8); dst[pos++] = (byte) (c >>> 16); dst[pos++] = (byte) (c >>> 24);
            }
            return pos;
        }
    }

    // =========================================================================
    // Math & Helpers
    // =========================================================================

    private static void rotateTri(Tri t, float cx, float sx, float cy, float sy) {
        float[] p0 = rotXY(t.x0, t.y0, t.z0, cx, sx, cy, sy);
        float[] p1 = rotXY(t.x1, t.y1, t.z1, cx, sx, cy, sy);
        float[] p2 = rotXY(t.x2, t.y2, t.z2, cx, sx, cy, sy);
        t.x0 = p0[0]; t.y0 = p0[1]; t.z0 = p0[2];
        t.x1 = p1[0]; t.y1 = p1[1]; t.z1 = p1[2];
        t.x2 = p2[0]; t.y2 = p2[1]; t.z2 = p2[2];
        float[] n0 = rotXY(t.nx0, t.ny0, t.nz0, cx, sx, cy, sy);
        float[] n1 = rotXY(t.nx1, t.ny1, t.nz1, cx, sx, cy, sy);
        float[] n2 = rotXY(t.nx2, t.ny2, t.nz2, cx, sx, cy, sy);
        t.nx0 = n0[0]; t.ny0 = n0[1]; t.nz0 = n0[2];
        t.nx1 = n1[0]; t.ny1 = n1[1]; t.nz1 = n1[2];
        t.nx2 = n2[0]; t.ny2 = n2[1]; t.nz2 = n2[2];
    }

    private static float[] rotXY(float x, float y, float z, float cx, float sx, float cy, float sy) {
        float y1 = y * cx - z * sx, z1 = y * sx + z * cx;
        float x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
        return new float[]{x2, y1, z2};
    }

    private static float[] bounds(List<Tri> tris) {
        float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f, minZ = 1e9f, maxZ = -1e9f;
        for (Tri t : tris) {
            minX = Math.min(minX, Math.min(t.x0, Math.min(t.x1, t.x2)));
            maxX = Math.max(maxX, Math.max(t.x0, Math.max(t.x1, t.x2)));
            minY = Math.min(minY, Math.min(t.y0, Math.min(t.y1, t.y2)));
            maxY = Math.max(maxY, Math.max(t.y0, Math.max(t.y1, t.y2)));
            minZ = Math.min(minZ, Math.min(t.z0, Math.min(t.z1, t.z2)));
            maxZ = Math.max(maxZ, Math.max(t.z0, Math.max(t.z1, t.z2)));
        }
        return new float[]{minX, maxX, minY, maxY, minZ, maxZ};
    }

    private static float triArea(Tri t) {
        float ax = t.x1 - t.x0, ay = t.y1 - t.y0, az = t.z1 - t.z0;
        float bx = t.x2 - t.x0, by = t.y2 - t.y0, bz = t.z2 - t.z0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        return 0.5f * (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
    }

    private static float dist3(float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static boolean matchesAny(String s, String[] kws) {
        if (kws == null) return false;
        for (String k : kws) if (s.contains(k)) return true;
        return false;
    }

    private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float smoothstep(float a, float b, float x) {
        float t = clamp01((x - a) / (b - a));
        return t * t * (3f - 2f * t);
    }
    private static float[] identity4() { return new float[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1}; }

    private static float[] nodeMatrix(Map<String, Object> node) {
        List<Object> m = list(node, "matrix");
        if (m != null && m.size() == 16) {
            float[] out = new float[16];
            for (int i = 0; i < 16; i++) out[i] = numFloat(m.get(i));
            return out;
        }
        float tx = 0, ty = 0, tz = 0, sx = 1, sy = 1, sz = 1, qx = 0, qy = 0, qz = 0, qw = 1;
        List<Object> tr = list(node, "translation");
        if (tr != null && tr.size() >= 3) { tx = numFloat(tr.get(0)); ty = numFloat(tr.get(1)); tz = numFloat(tr.get(2)); }
        List<Object> sc = list(node, "scale");
        if (sc != null && sc.size() >= 3) { sx = numFloat(sc.get(0)); sy = numFloat(sc.get(1)); sz = numFloat(sc.get(2)); }
        List<Object> rt = list(node, "rotation");
        if (rt != null && rt.size() >= 4) { qx = numFloat(rt.get(0)); qy = numFloat(rt.get(1)); qz = numFloat(rt.get(2)); qw = numFloat(rt.get(3)); }
        float x2 = qx + qx, y2 = qy + qy, z2 = qz + qz;
        float xx = qx * x2, xy = qx * y2, xz = qx * z2, yy = qy * y2, yz = qy * z2, zz = qz * z2;
        float wx = qw * x2, wy = qw * y2, wz = qw * z2;
        return new float[]{
                (1 - (yy + zz)) * sx, (xy + wz) * sx, (xz - wy) * sx, 0,
                (xy - wz) * sy, (1 - (xx + zz)) * sy, (yz + wx) * sy, 0,
                (xz + wy) * sz, (yz - wx) * sz, (1 - (xx + yy)) * sz, 0,
                tx, ty, tz, 1
        };
    }

    private static float[] mul4(float[] a, float[] b) {
        float[] r = new float[16];
        for (int col = 0; col < 4; col++)
            for (int row = 0; row < 4; row++) {
                float s = 0;
                for (int k = 0; k < 4; k++) s += a[k * 4 + row] * b[col * 4 + k];
                r[col * 4 + row] = s;
            }
        return r;
    }

    private static float[] mulPoint(float[] m, float x, float y, float z) {
        return new float[]{
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14]
        };
    }

    private static float[] mulVec4(float[] m, float x, float y, float z) {
        return new float[]{
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14],
                m[3] * x + m[7] * y + m[11] * z + m[15]
        };
    }

    private static float det3(float[] m) {
        return m[0] * (m[5] * m[10] - m[9] * m[6])
                - m[4] * (m[1] * m[10] - m[9] * m[2])
                + m[8] * (m[1] * m[6] - m[5] * m[2]);
    }

    private static float[] normalMatrix3(float[] m) {
        float a00 = m[0], a01 = m[4], a02 = m[8];
        float a10 = m[1], a11 = m[5], a12 = m[9];
        float a20 = m[2], a21 = m[6], a22 = m[10];
        return new float[]{
                a11 * a22 - a12 * a21, -(a01 * a22 - a02 * a21), a01 * a12 - a02 * a11,
                -(a10 * a22 - a12 * a20), a00 * a22 - a02 * a20, -(a00 * a12 - a02 * a10),
                a10 * a21 - a11 * a20, -(a00 * a21 - a01 * a20), a00 * a11 - a01 * a10
        };
    }

    private static float[] mulNormal(float[] nm, float x, float y, float z) {
        float nx = nm[0] * x + nm[3] * y + nm[6] * z;
        float ny = nm[1] * x + nm[4] * y + nm[7] * z;
        float nz = nm[2] * x + nm[5] * y + nm[8] * z;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
        return new float[]{nx / l, ny / l, nz / l};
    }

    private static float[] lookAt(float ex, float ey, float ez, float tx, float ty, float tz) {
        float fx = tx - ex, fy = ty - ey, fz = tz - ez;
        float fl = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= fl; fy /= fl; fz /= fl;
        float sx = -fz, sy = 0, sz = fx;
        float sl = (float) Math.sqrt(sx * sx + sz * sz);
        sx /= sl; sz /= sl;
        float ux = sy * fz - sz * fy, uy = sz * fx - sx * fz, uz = sx * fy - sy * fx;
        return new float[]{
                sx, ux, -fx, 0, sy, uy, -fy, 0, sz, uz, -fz, 0,
                -(sx * ex + sy * ey + sz * ez), -(ux * ex + uy * ey + uz * ez), (fx * ex + fy * ey + fz * ez), 1
        };
    }

    private static float[] perspective(float fovDeg, float aspect, float near, float far) {
        float f = 1f / (float) Math.tan(Math.toRadians(fovDeg) * 0.5);
        return new float[]{
                f / aspect, 0, 0, 0, 0, f, 0, 0,
                0, 0, (far + near) / (near - far), -1,
                0, 0, (2f * far * near) / (near - far), 0
        };
    }

    private static float[] unprojectRay(float ndcX, float ndcY, float fovDeg, float aspect, float[] view) {
        float tanHalf = (float) Math.tan(Math.toRadians(fovDeg) * 0.5);
        float vx = ndcX * aspect * tanHalf, vy = ndcY * tanHalf, vz = -1f;
        float wx = view[0] * vx + view[1] * vy + view[2] * vz;
        float wy = view[4] * vx + view[5] * vy + view[6] * vz;
        float wz = view[8] * vx + view[9] * vy + view[10] * vz;
        float l = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
        return new float[]{wx / l, wy / l, wz / l};
    }

    private static void putIntLE(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF); out.write((v >>> 8) & 0xFF); out.write((v >>> 16) & 0xFF); out.write((v >>> 24) & 0xFF);
    }
    private static void putShortLE(ByteArrayOutputStream out, short v) {
        out.write(v & 0xFF); out.write((v >>> 8) & 0xFF);
    }
    private static void putFloatLE(ByteArrayOutputStream out, float v) { putIntLE(out, Float.floatToRawIntBits(v)); }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) { return (Map<String, Object>) o; }
    @SuppressWarnings("unchecked")
    private static List<Object> list(Map<String, Object> m, String k) { return m == null ? null : (List<Object>) m.get(k); }
    private static String str(Map<String, Object> m, String k) { Object o = m == null ? null : m.get(k); return o == null ? null : o.toString(); }
    private static int numInt(Object o) { return ((Number) o).intValue(); }
    private static float numFloat(Object o) { return ((Number) o).floatValue(); }

    static final class JsonParser {
        private final String s; private int i;
        JsonParser(String s) { this.s = s; }
        static Object parse(String s) { return new JsonParser(s).parseVal(); }
        private void ws() { while (i < s.length() && s.charAt(i) <= ' ') i++; }
        private Object parseVal() {
            ws(); char c = s.charAt(i);
            if (c == '{') return parseObj();
            if (c == '[') return parseArr();
            if (c == '"') return parseStr();
            if (c == 't') { i += 4; return Boolean.TRUE; }
            if (c == 'f') { i += 5; return Boolean.FALSE; }
            if (c == 'n') { i += 4; return null; }
            return parseNum();
        }
        private Map<String, Object> parseObj() {
            Map<String, Object> m = new LinkedHashMap<>(); i++; ws();
            if (s.charAt(i) == '}') { i++; return m; }
            while (true) { ws(); String k = parseStr(); ws(); i++; m.put(k, parseVal()); ws(); if (s.charAt(i++) == '}') return m; }
        }
        private List<Object> parseArr() {
            List<Object> l = new ArrayList<>(); i++; ws();
            if (s.charAt(i) == ']') { i++; return l; }
            while (true) { l.add(parseVal()); ws(); if (s.charAt(i++) == ']') return l; }
        }
        private String parseStr() {
            i++; StringBuilder sb = new StringBuilder();
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"', '\\', '/' -> sb.append(e);
                        case 'n' -> sb.append('\n'); case 'r' -> sb.append('\r'); case 't' -> sb.append('\t');
                        case 'u' -> { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                        default -> sb.append(e);
                    }
                } else sb.append(c);
            }
        }
        private Number parseNum() {
            int start = i; if (s.charAt(i) == '-') i++;
            while (i < s.length()) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') i++; else break;
            }
            String sub = s.substring(start, i);
            return (sub.indexOf('.') >= 0 || sub.indexOf('e') >= 0 || sub.indexOf('E') >= 0)
                    ? Double.parseDouble(sub) : Long.parseLong(sub);
        }
    }
}
