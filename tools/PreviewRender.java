package com.impactvalley.mobile;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import javax.imageio.ImageIO;

/** Offline visual preview of the procedural geometry. It is not an APK capture. */
public final class PreviewRender {
    private static final int WIDTH = 1600, HEIGHT = 900;
    // The camera looks south along the existing four-lane highway, about 200 m
    // north of the county bridge. Scene coordinates keep the car close to zero.
    private static final float HIGHWAY_ORIGIN_Z = -420f;
    private static final ArrayList<Face> faces = new ArrayList<>();
    private static final float[] eye = {5.0f, 3.6f, 11f};
    private static final float[] forward = normalize(-5.0f, -2.5f, -30f);
    private static final float[] right = normalize(-forward[2], 0f, forward[0]);
    private static final float[] up = cross(right, forward);
    private static final float focal = 810f;

    private static final class Face {
        final float[][] points;
        final Color color;
        final int layer;
        float distance;
        Face(Color color, int layer, float[]... points) {
            this.color = color;
            this.layer = layer;
            this.points = points;
            for (float[] point : points) distance += depth(point);
            distance /= points.length;
        }
    }

    public static void main(String[] args) throws Exception {
        String destination = args.length == 0 ? "preview/impact-valley-preview.png" : args[0];
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(61, 104, 133), 0, 540,
                new Color(164, 183, 177)));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        sky(g);
        g.setColor(new Color(47, 61, 64));
        g.fillRect(0, 520, WIDTH, HEIGHT - 520);

        world();
        sedan(-2.8f, 0f, 0f, new Color(32, 163, 175));
        sedan(2.8f, -29f, 0f, new Color(181, 63, 65));
        sedan(-8.5f, -51f, 0f, new Color(212, 165, 79));
        sedan(8.5f, -70f, (float) Math.PI, new Color(77, 113, 152));
        sedan(-2.8f, -92f, 0f, new Color(198, 204, 198));
        faces.sort(Comparator.comparingInt((Face face) -> face.layer)
                .thenComparing(Comparator.comparingDouble(
                        (Face face) -> face.distance).reversed()));
        for (Face face : faces) drawFace(g, face);
        rain(g);
        roadSignText(g);
        hud(g);
        g.dispose();
        File file = new File(destination);
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file.getAbsolutePath());
    }

    private static void world() {
        for (int z = -185; z < 29; z += 8) for (int x = -112; x < 112; x += 8) {
            float h0 = groundHeight(x, z);
            float h1 = groundHeight(x + 8f, z);
            float h2 = groundHeight(x + 8f, z + 8f);
            float h3 = groundHeight(x, z + 8f);
            Color ground = ((x + z) / 8 & 1) == 0
                    ? new Color(66, 101, 78) : new Color(73, 110, 83);
            groundFace(ground, p(x,h0,z), p(x+8,h1,z),
                    p(x+8,h2,z+8), p(x,h3,z+8));
        }
        // The asphalt dimensions and marking positions below match RoadNetwork.
        for (int z = -180; z < 29; z += 6) {
            float far = z, near = z + 6f;
            float halfFar = RoadNetwork.highwayHalfWidth(HIGHWAY_ORIGIN_Z + far);
            float halfNear = RoadNetwork.highwayHalfWidth(HIGHWAY_ORIGIN_Z + near);
            roadFace(new Color(104, 101, 92), p(-halfFar-2.3f,.017f,far),
                    p(halfFar+2.3f,.017f,far),p(halfNear+2.3f,.017f,near),
                    p(-halfNear-2.3f,.017f,near));
            Color asphalt = (z / 6 & 1) == 0 ? new Color(45, 59, 63)
                    : new Color(48, 61, 65);
            roadFace(asphalt, p(-halfFar,.03f,far),p(halfFar,.03f,far),
                    p(halfNear,.03f,near),p(-halfNear,.03f,near));
            for (float side : new float[]{-1f,1f}) {
                float edge = side * (halfFar - 1.2f);
                stripe(new Color(196, 210, 205), edge, z, z + 6f, .085f);
                for (float rumble = 0f; rumble < 6f; rumble += 2f)
                    stripe(new Color(74, 88, 90), side * (halfFar-.7f),
                            z + rumble, z + rumble + .85f, .37f);
            }
            stripe(new Color(228, 184, 68), 0f, z, z + 6f, .22f);
            if (Math.floorMod(z + 420, 24) < 6) {
                stripe(new Color(199, 213, 207), -5.85f,z,z+6f,.11f);
                stripe(new Color(199, 213, 207), 5.85f,z,z+6f,.11f);
            }
            // Thin blue grey reflection strips give the damp road some depth.
            if (z % 18 == 0)
                stripe(new Color(62, 89, 92), -3.5f, z, z + 2.5f, .18f);
        }
        for (int z=-34; z<27; z+=8) for(float side:new float[]{-1f,1f}) {
            float x=side*15.5f;
            box(x,.75f,z,.13f,.12f,6.0f,new Color(163,177,173));
            box(x,.42f,z,.12f,.78f,.12f,new Color(120,139,137));
        }
        for (int i=0;i<72;i++) {
            float x=(float)Math.sin(i*81.23)*97f;
            float z=(float)Math.cos(i*36.77)*143f;
            if (Math.abs(x)<18f) continue;
            float y=groundHeight(x,z);
            tree(x,y,z,2.3f+(i%6)*.58f);
        }
        // A highway sign announces the real raised county bridge ahead.
        box(18.3f,2.7f,-53f,.18f,5.4f,.18f,new Color(124,144,140));
        box(18.3f,4.75f,-53f,6.8f,2.3f,.24f,new Color(30,91,90));
    }

    private static void sky(Graphics2D g) {
        for (int layer=0; layer<3; layer++) {
            Path2D.Float ridge = new Path2D.Float();
            int floor = 426 + layer * 23;
            ridge.moveTo(0, HEIGHT);
            ridge.lineTo(0, floor - 12);
            for (int x=0; x<=WIDTH+80; x+=80) {
                double wave = Math.sin(x*.0041 + layer*.91)*22
                        + Math.sin(x*.0117 + layer*1.8)*8;
                ridge.lineTo(x, floor + wave);
            }
            ridge.lineTo(WIDTH, HEIGHT);
            ridge.closePath();
            g.setColor(layer==0 ? new Color(96,132,134)
                    : layer==1 ? new Color(87,127,125)
                    : new Color(77,116,107));
            g.fill(ridge);
        }
        g.setColor(new Color(216, 225, 220, 23));
        for(int i=0;i<12;i++) {
            int x=((i*283+111)%1850)-140;
            int y=108+(i*47)%240;
            g.fillOval(x,y,240+(i%3)*50,47+(i%4)*12);
        }
    }

    private static void rain(Graphics2D g) {
        g.setStroke(new BasicStroke(1.1f));
        for (int i=0;i<105;i++) {
            int x=(i*421+69)%WIDTH;
            int y=(i*193+37)%HEIGHT;
            int length=8+i%12;
            g.setColor(i%5==0 ? new Color(207,233,230,70)
                    : new Color(183,219,223,38));
            g.drawLine(x,y,x-3,y+length);
        }
    }

    private static void roadSignText(Graphics2D g) {
        float[] pos=project(p(18.3f,5.25f,-52.86f));
        if(pos==null) return;
        int x=Math.round(pos[0]), y=Math.round(pos[1]);
        g.setFont(new Font("SansSerif",Font.BOLD,13));
        g.setColor(new Color(232,241,230));
        g.drawString("COUNTY",x-28,y);
        g.drawString("BRIDGE",x-28,y+15);
    }

    private static float groundHeight(float x, float z) {
        return RoadNetwork.terrainHeight(x, HIGHWAY_ORIGIN_Z + z);
    }

    private static void stripe(Color color, float x, float z0, float z1, float half) {
        roadFace(color,p(x-half,.067f,z0),p(x+half,.067f,z0),
                p(x+half,.067f,z1),p(x-half,.067f,z1));
    }

    private static void sedan(float px, float pz, float yaw, Color paint) {
        float base = groundHeight(px, pz);
        Color light = mix(paint, Color.WHITE, .30f);
        Color dark = mix(paint, Color.BLACK, .28f);
        float[] sections = {-2.43f,-2.10f,-1.65f,-1.1f,-.55f,0f,.55f,1.1f,1.65f,2.10f,2.42f};
        for (int i=0;i<sections.length-1;i++) {
            float a=sections[i], b=sections[i+1];
            quadCar(px,base,pz,yaw,paint,
                    local(-half(a),.42f,a),local(-half(b),.42f,b),
                    local(-half(b),height(b),b),local(-half(a),height(a),a));
            quadCar(px,base,pz,yaw,dark,
                    local(half(a),.42f,a),local(half(a),height(a),a),
                    local(half(b),height(b),b),local(half(b),.42f,b));
            quadCar(px,base,pz,yaw,light,
                    local(-half(a),height(a),a),local(-half(b),height(b),b),
                    local(half(b),height(b),b),local(half(a),height(a),a));
        }
        quadCar(px,base,pz,yaw,dark,local(-.76f,.4f,-2.43f),local(.76f,.4f,-2.43f),
                local(.76f,.8f,-2.43f),local(-.76f,.8f,-2.43f));
        quadCar(px,base,pz,yaw,paint,local(-.76f,.4f,2.42f),local(.76f,.4f,2.42f),
                local(.76f,.8f,2.42f),local(-.76f,.8f,2.42f));
        quadCar(px,base,pz,yaw,light,local(-.67f,1.64f,-.62f),local(.67f,1.64f,-.62f),
                local(.67f,1.64f,.62f),local(-.67f,1.64f,.62f));
        Color glass = new Color(82, 131, 150, 225);
        quadCar(px,base,pz,yaw,glass,local(-.79f,1.12f,-.98f),local(.79f,1.12f,-.98f),
                local(.61f,1.62f,-.62f),local(-.61f,1.62f,-.62f));
        quadCar(px,base,pz,yaw,glass,local(-.79f,1.12f,1.08f),local(.79f,1.12f,1.08f),
                local(.61f,1.62f,.62f),local(-.61f,1.62f,.62f));
        for (float side : new float[]{-1f, 1f}) {
            quadCar(px,base,pz,yaw,glass,local(side*.84f,1.14f,-.86f),
                    local(side*.70f,1.61f,-.57f),local(side*.70f,1.61f,.02f),
                    local(side*.84f,1.14f,.02f));
            quadCar(px,base,pz,yaw,glass,local(side*.84f,1.14f,.13f),
                    local(side*.70f,1.61f,.13f),local(side*.70f,1.61f,.56f),
                    local(side*.84f,1.14f,.96f));
            for (float wz : new float[]{-1.47f,1.43f}) wheel(px,base,pz,yaw,side*.94f,.43f,wz);
            quadCar(px,base,pz,yaw,new Color(26,42,48),
                    local(side*.942f,.38f,-1.0f),local(side*.942f,.38f,1.02f),
                    local(side*.942f,.49f,1.02f),local(side*.942f,.49f,-1.0f));
            quadCar(px,base,pz,yaw,new Color(171,193,195),
                    local(side*.945f,.94f,-.55f),local(side*.945f,.94f,-.28f),
                    local(side*.945f,.97f,-.28f),local(side*.945f,.97f,-.55f));
            quadCar(px,base,pz,yaw,new Color(171,193,195),
                    local(side*.945f,.94f,.52f),local(side*.945f,.94f,.79f),
                    local(side*.945f,.97f,.79f),local(side*.945f,.97f,.52f));
            box(px+side*.95f,base+1.11f,pz-.63f,.20f,.09f,.27f,new Color(26,44,50));
        }
        quadCar(px,base,pz,yaw,new Color(34,48,52),
                local(-.72f,.36f,2.46f),local(.72f,.36f,2.46f),
                local(.72f,.45f,2.46f),local(-.72f,.45f,2.46f));
        quadCar(px,base,pz,yaw,new Color(34,48,52),
                local(-.72f,.36f,-2.46f),local(.72f,.36f,-2.46f),
                local(.72f,.45f,-2.46f),local(-.72f,.45f,-2.46f));
        quadCar(px,base,pz,yaw,new Color(28,40,47),local(-.48f,.57f,-2.46f),
                local(.48f,.57f,-2.46f),local(.48f,.76f,-2.46f),local(-.48f,.76f,-2.46f));
        for(float side:new float[]{-1,1}) {
            quadCar(px,base,pz,yaw,new Color(237,242,224),local(side*.47f,.77f,-2.46f),
                    local(side*.78f,.75f,-2.42f),local(side*.78f,.94f,-2.36f),
                    local(side*.45f,.94f,-2.4f));
            quadCar(px,base,pz,yaw,new Color(185,57,63),local(side*.48f,.76f,2.43f),
                    local(side*.8f,.75f,2.4f),local(side*.79f,.95f,2.34f),
                    local(side*.46f,.95f,2.41f));
        }
    }

    private static void wheel(float px,float base,float pz,float yaw,float x,float y,float z) {
        float[][] edge = new float[16][];
        float[][] rim = new float[16][];
        for(int i=0;i<16;i++) {
            float angle=(float)(i*Math.PI/8);
            edge[i]=worldCar(px,base,pz,yaw,x,y+.40f*(float)Math.cos(angle),z+.40f*(float)Math.sin(angle));
            rim[i]=worldCar(px,base,pz,yaw,x+(x>0?.01f:-.01f),
                    y+.21f*(float)Math.cos(angle),z+.21f*(float)Math.sin(angle));
        }
        face(new Color(24,29,32),edge);
        face(new Color(125,147,150),rim);
    }

    private static void tree(float x,float y,float z,float h) {
        box(x,y+h*.15f,z,.23f,h*.3f,.23f,new Color(92,68,48));
        for(int layer=0;layer<3;layer++) {
            float top=y+h*(.91f-layer*.18f), bottom=y+h*(.33f+layer*.17f);
            float radius=h*(.31f-layer*.06f);
            for(int side=0;side<4;side++) {
                float a=(float)(side*Math.PI/2),b=(float)((side+1)*Math.PI/2);
                face(layer==0?new Color(55,94,74):new Color(62,109,78),
                        p(x+radius*(float)Math.cos(a),bottom,z+radius*(float)Math.sin(a)),
                        p(x+radius*(float)Math.cos(b),bottom,z+radius*(float)Math.sin(b)),
                        p(x,top,z));
            }
        }
    }

    private static void box(float x,float y,float z,float sx,float sy,float sz,Color color) {
        float l=x-sx/2,r=x+sx/2,b=y-sy/2,t=y+sy/2,n=z-sz/2,f=z+sz/2;
        face(mix(color,Color.WHITE,.10f),p(l,t,n),p(r,t,n),p(r,t,f),p(l,t,f));
        face(mix(color,Color.BLACK,.11f),p(l,b,n),p(r,b,n),p(r,t,n),p(l,t,n));
        face(mix(color,Color.BLACK,.22f),p(r,b,n),p(r,b,f),p(r,t,f),p(r,t,n));
        face(color,p(l,b,f),p(r,b,f),p(r,t,f),p(l,t,f));
        face(mix(color,Color.BLACK,.16f),p(l,b,n),p(l,b,f),p(l,t,f),p(l,t,n));
    }

    private static void quadCar(float x,float y,float z,float yaw,Color color,
                                float[] a,float[] b,float[] c,float[] d) {
        face(color,worldCar(x,y,z,yaw,a[0],a[1],a[2]),
                worldCar(x,y,z,yaw,b[0],b[1],b[2]),
                worldCar(x,y,z,yaw,c[0],c[1],c[2]),
                worldCar(x,y,z,yaw,d[0],d[1],d[2]));
    }
    private static float[] worldCar(float x,float y,float z,float yaw,float lx,float ly,float lz) {
        float c=(float)Math.cos(yaw),s=(float)Math.sin(yaw);
        return p(x+c*lx-s*lz,y+ly,z+s*lx+c*lz);
    }
    private static float half(float z) { return .74f+.18f*Math.min(1f,(2.44f-Math.abs(z))/.45f); }
    private static float height(float z) { return .79f+.31f*Math.min(1f,(2.44f-Math.abs(z))/.68f); }
    private static float[] local(float x,float y,float z) { return p(x,y,z); }
    private static float[] p(float x,float y,float z) { return new float[]{x,y,z}; }
    private static void groundFace(Color color,float[]... vertices) {
        faces.add(new Face(color,0,vertices));
    }
    private static void roadFace(Color color,float[]... vertices) {
        faces.add(new Face(color,1,vertices));
    }
    private static void face(Color color,float[]... vertices) {
        faces.add(new Face(color,2,vertices));
    }

    private static void drawFace(Graphics2D g,Face face) {
        if (face.distance < .5f) return;
        int[] xs=new int[face.points.length],ys=new int[face.points.length];
        for(int i=0;i<face.points.length;i++) {
            float[] point=project(face.points[i]);
            if(point==null) return;
            xs[i]=Math.round(point[0]);ys[i]=Math.round(point[1]);
        }
        g.setColor(face.color);
        g.fillPolygon(xs,ys,xs.length);
    }
    private static float depth(float[] p) {
        return (p[0]-eye[0])*forward[0]+(p[1]-eye[1])*forward[1]+(p[2]-eye[2])*forward[2];
    }
    private static float[] project(float[] p) {
        float dx=p[0]-eye[0],dy=p[1]-eye[1],dz=p[2]-eye[2];
        float depth=dx*forward[0]+dy*forward[1]+dz*forward[2];
        if(depth<.15f) return null;
        return new float[]{WIDTH*.5f+focal*(dx*right[0]+dy*right[1]+dz*right[2])/depth,
                HEIGHT*.5f-focal*(dx*up[0]+dy*up[1]+dz*up[2])/depth};
    }
    private static float[] normalize(float x,float y,float z) {
        float inv=1f/(float)Math.sqrt(x*x+y*y+z*z);
        return p(x*inv,y*inv,z*inv);
    }
    private static float[] cross(float[] a,float[] b) {
        return p(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]);
    }
    private static Color mix(Color a,Color b,float t) {
        return new Color(Math.round(a.getRed()*(1-t)+b.getRed()*t),
                Math.round(a.getGreen()*(1-t)+b.getGreen()*t),
                Math.round(a.getBlue()*(1-t)+b.getBlue()*t));
    }

    private static void hud(Graphics2D g) {
        Color panel = new Color(6,23,31,193);
        Color cyan = new Color(45,216,222);
        Color white = new Color(236,247,249);
        Color muted = new Color(174,201,205);
        Color orange = new Color(227,183,84);
        g.setColor(new Color(6,23,31,216));
        g.fillRoundRect(22,18,WIDTH-44,86,22,22);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,29));
        g.drawString("IMPACT VALLEY",48,58);
        g.setFont(new Font("SansSerif",Font.BOLD,16));
        g.setColor(cyan);
        g.drawString("TEST GROUNDS",50,82);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,17));
        g.drawString("CHASE CAMERA",425,69);
        String[] top={"ROUTE","REPLAY","REPAIR","RESET","CAMERA","PAUSE"};
        for(int i=0;i<top.length;i++) {
            int x=660+i*150;
            g.setColor(new Color(24,58,69));
            g.fillRoundRect(x,35,138,53,16,16);
            g.setColor(i==5 ? orange : i<2 ? cyan : white);
            g.drawString(top[i],x+(138-top[i].length()*10)/2,68);
        }

        g.setColor(panel);
        g.fillRoundRect(32,125,362,137,24,24);
        g.setFont(new Font("SansSerif",Font.BOLD,17));
        g.setColor(white);
        g.drawString("STRUCTURE",53,162);
        g.drawString("ENGINE",53,220);
        g.setColor(new Color(64,90,93));
        g.fillRoundRect(180,145,139,17,9,9);
        g.fillRoundRect(180,203,139,17,9,9);
        g.setColor(cyan);
        g.fillRoundRect(180,145,139,17,9,9);
        g.fillRoundRect(180,203,139,17,9,9);
        g.setColor(white);
        g.drawString("100%",340,163);
        g.drawString("100%",340,221);

        g.setColor(panel);
        g.fillRoundRect(32,274,362,88,21,21);
        g.setFont(new Font("SansSerif",Font.BOLD,17));
        g.setColor(cyan);
        g.drawString("TURBO  LV 4",53,307);
        g.setColor(white);
        g.drawString("SPOOL  78%",53,337);
        g.setColor(new Color(50,91,97));
        g.fillRoundRect(197,320,171,13,7,7);
        g.setColor(cyan);
        g.fillRoundRect(197,320,133,13,7,7);

        g.setColor(panel);
        g.fillRoundRect(32,374,362,72,20,20);
        g.setColor(muted);
        g.setFont(new Font("SansSerif",Font.BOLD,16));
        g.drawString("WEATHER",53,401);
        g.setColor(white);
        g.drawString("DRIZZLE  •  WET ASPHALT",53,427);

        g.setColor(panel);
        g.fillRoundRect(490,126,666,102,22,22);
        g.setColor(cyan);
        g.setFont(new Font("SansSerif",Font.BOLD,17));
        g.drawString("COUNTY BRIDGE",514,159);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,30));
        g.drawString("CONTINUE AHEAD",514,201);
        g.setColor(orange);
        g.setFont(new Font("SansSerif",Font.BOLD,22));
        g.drawString("0.2 KM",1035,200);

        miniMap(g,panel,cyan,white,orange);

        g.setColor(new Color(8,30,40,209));
        g.fill(new Ellipse2D.Float(725,650,224,224));
        g.setColor(cyan);
        g.setStroke(new BasicStroke(8f));
        g.drawArc(744,669,186,186,145,230);
        g.setFont(new Font("SansSerif",Font.BOLD,54));
        g.setColor(white);
        g.drawString("146",779,765);
        g.setFont(new Font("SansSerif",Font.BOLD,16));
        g.setColor(cyan);
        g.drawString("KM/H",810,793);
        g.setColor(orange);
        g.setFont(new Font("SansSerif",Font.BOLD,22));
        g.drawString("4",891,707);
        g.setColor(muted);
        g.setFont(new Font("SansSerif",Font.BOLD,16));
        g.drawString("4,850 RPM  •  SEQ",773,831);
        button(g,120,747,75,"<",cyan);
        button(g,310,747,75,">",cyan);
        button(g,1090,677,57,"UP",cyan);
        button(g,1090,805,57,"DOWN",orange);
        button(g,1300,747,78,"BRAKE",new Color(248,103,91));
        button(g,1490,747,88,"GO",cyan);
        g.setColor(new Color(6,23,31,221));
        g.fillRoundRect(477,864,648,27,10,10);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,13));
        g.drawString("CODE-DERIVED VISUAL PREVIEW  •  NOT AN APK SCREENSHOT",579,883);
    }

    private static void miniMap(Graphics2D g,Color panel,Color cyan,
                                Color white,Color orange) {
        g.setColor(panel);
        g.fillRoundRect(1323,125,245,320,21,21);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,16));
        g.drawString("LOCAL MAP",1343,154);
        g.setColor(new Color(37,55,57));
        g.fillRoundRect(1342,168,207,252,12,12);
        g.setStroke(new BasicStroke(14f));
        g.setColor(new Color(92,108,108));
        g.drawLine(1442,175,1442,413);
        g.setStroke(new BasicStroke(6f));
        g.drawLine(1394,287,1520,287);
        g.drawLine(1472,175,1472,413);
        g.setColor(orange);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(1442,175,1442,413);
        g.setColor(cyan);
        g.setStroke(new BasicStroke(4f));
        g.drawLine(1438,246,1438,287);
        g.fillOval(1433,238,13,13);
        g.setColor(white);
        for (int[] car : new int[][]{{1450,255},{1435,269},{1463,276},
                {1438,293}}) g.fillOval(car[0],car[1],5,5);
        g.setColor(orange);
        g.fillOval(1432,282,12,12);
        g.setColor(white);
        g.setFont(new Font("SansSerif",Font.BOLD,13));
        g.drawString("COUNTY BRIDGE",1356,407);
    }
    private static void button(Graphics2D g,int x,int y,int radius,String text,Color color) {
        g.setColor(new Color(6,23,31,175));
        g.fillOval(x-radius,y-radius,radius*2,radius*2);
        g.setStroke(new BasicStroke(4));
        g.setColor(color);
        g.drawOval(x-radius+3,y-radius+3,radius*2-6,radius*2-6);
        g.setFont(new Font("SansSerif",Font.BOLD,text.length()==1?48:25));
        g.drawString(text,x-text.length()*10,y+10);
    }
}
