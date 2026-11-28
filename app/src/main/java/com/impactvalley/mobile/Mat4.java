package com.impactvalley.mobile;

/** Pure Java 4x4 column-major matrix operations matching android.opengl.Matrix. */
public final class Mat4 {
    private Mat4() { }

    public static void setIdentityM(float[] sm, int smOffset) {
        for (int i = 0; i < 16; i++) sm[smOffset + i] = 0f;
        for (int i = 0; i < 16; i += 5) sm[smOffset + i] = 1f;
    }

    public static void multiplyMM(float[] result, int resultOffset,
                                  float[] lhs, int lhsOffset,
                                  float[] rhs, int rhsOffset) {
        float[] tmp = (result == lhs || result == rhs) ? new float[16] : null;
        float[] out = tmp != null ? tmp : result;
        int outOffset = tmp != null ? 0 : resultOffset;
        for (int col = 0; col < 4; col++) {
            float r0 = rhs[rhsOffset + col * 4];
            float r1 = rhs[rhsOffset + col * 4 + 1];
            float r2 = rhs[rhsOffset + col * 4 + 2];
            float r3 = rhs[rhsOffset + col * 4 + 3];
            for (int row = 0; row < 4; row++) {
                out[outOffset + col * 4 + row] =
                        lhs[lhsOffset + row] * r0
                        + lhs[lhsOffset + 4 + row] * r1
                        + lhs[lhsOffset + 8 + row] * r2
                        + lhs[lhsOffset + 12 + row] * r3;
            }
        }
        if (tmp != null) {
            System.arraycopy(tmp, 0, result, resultOffset, 16);
        }
    }

    public static void translateM(float[] m, int mOffset, float x, float y, float z) {
        for (int i = 0; i < 4; i++) {
            int mi = mOffset + i;
            m[12 + mi] += m[mi] * x + m[4 + mi] * y + m[8 + mi] * z;
        }
    }

    public static void scaleM(float[] m, int mOffset, float x, float y, float z) {
        for (int i = 0; i < 4; i++) {
            int mi = mOffset + i;
            m[mi] *= x;
            m[4 + mi] *= y;
            m[8 + mi] *= z;
        }
    }

    public static void rotateM(float[] m, int mOffset, float a, float x, float y, float z) {
        float[] rm = new float[16];
        setRotateM(rm, 0, a, x, y, z);
        multiplyMM(m, mOffset, m, mOffset, rm, 0);
    }

    private static void setRotateM(float[] rm, int rmOffset, float a, float x, float y, float z) {
        rm[rmOffset + 3] = 0f;
        rm[rmOffset + 7] = 0f;
        rm[rmOffset + 11] = 0f;
        rm[rmOffset + 12] = 0f;
        rm[rmOffset + 13] = 0f;
        rm[rmOffset + 14] = 0f;
        rm[rmOffset + 15] = 1f;
        a *= (float) (Math.PI / 180.0);
        float s = (float) Math.sin(a);
        float c = (float) Math.cos(a);
        if (1.0f == x && 0.0f == y && 0.0f == z) {
            rm[rmOffset + 5] = c; rm[rmOffset + 10] = c;
            rm[rmOffset + 6] = s; rm[rmOffset + 9] = -s;
            rm[rmOffset + 1] = 0f; rm[rmOffset + 2] = 0f;
            rm[rmOffset + 4] = 0f; rm[rmOffset + 8] = 0f;
            rm[rmOffset + 0] = 1f;
        } else if (0.0f == x && 1.0f == y && 0.0f == z) {
            rm[rmOffset + 0] = c; rm[rmOffset + 10] = c;
            rm[rmOffset + 8] = s; rm[rmOffset + 2] = -s;
            rm[rmOffset + 1] = 0f; rm[rmOffset + 4] = 0f;
            rm[rmOffset + 6] = 0f; rm[rmOffset + 9] = 0f;
            rm[rmOffset + 5] = 1f;
        } else if (0.0f == x && 0.0f == y && 1.0f == z) {
            rm[rmOffset + 0] = c; rm[rmOffset + 5] = c;
            rm[rmOffset + 1] = s; rm[rmOffset + 4] = -s;
            rm[rmOffset + 2] = 0f; rm[rmOffset + 6] = 0f;
            rm[rmOffset + 8] = 0f; rm[rmOffset + 9] = 0f;
            rm[rmOffset + 10] = 1f;
        } else {
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (1.0f != len && len > 0f) {
                float recipLen = 1.0f / len;
                x *= recipLen;
                y *= recipLen;
                z *= recipLen;
            }
            float nc = 1.0f - c;
            float xy = x * y;
            float yz = y * z;
            float zx = z * x;
            float xs = x * s;
            float ys = y * s;
            float zs = z * s;
            rm[rmOffset + 0] = x * x * nc + c;
            rm[rmOffset + 4] = xy * nc - zs;
            rm[rmOffset + 8] = zx * nc + ys;
            rm[rmOffset + 1] = xy * nc + zs;
            rm[rmOffset + 5] = y * y * nc + c;
            rm[rmOffset + 9] = yz * nc - xs;
            rm[rmOffset + 2] = zx * nc - ys;
            rm[rmOffset + 6] = yz * nc + xs;
            rm[rmOffset + 10] = z * z * nc + c;
        }
    }

    public static void perspectiveM(float[] m, int offset,
                                    float fovy, float aspect, float zNear, float zFar) {
        float f = 1.0f / (float) Math.tan(fovy * (Math.PI / 360.0));
        float rangeReciprocal = 1.0f / (zNear - zFar);
        m[offset + 0] = f / aspect;
        m[offset + 1] = 0f;
        m[offset + 2] = 0f;
        m[offset + 3] = 0f;
        m[offset + 4] = 0f;
        m[offset + 5] = f;
        m[offset + 6] = 0f;
        m[offset + 7] = 0f;
        m[offset + 8] = 0f;
        m[offset + 9] = 0f;
        m[offset + 10] = (zFar + zNear) * rangeReciprocal;
        m[offset + 11] = -1.0f;
        m[offset + 12] = 0f;
        m[offset + 13] = 0f;
        m[offset + 14] = 2.0f * zFar * zNear * rangeReciprocal;
        m[offset + 15] = 0f;
    }

    public static void setLookAtM(float[] rm, int rmOffset,
                                  float eyeX, float eyeY, float eyeZ,
                                  float centerX, float centerY, float centerZ,
                                  float upX, float upY, float upZ) {
        float fx = centerX - eyeX;
        float fy = centerY - eyeY;
        float fz = centerZ - eyeZ;
        float rlf = 1.0f / (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx *= rlf;
        fy *= rlf;
        fz *= rlf;

        float sx = fy * upZ - fz * upY;
        float sy = fz * upX - fx * upZ;
        float sz = fx * upY - fy * upX;
        float rls = 1.0f / (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx *= rls;
        sy *= rls;
        sz *= rls;

        float ux = sy * fz - sz * fy;
        float uy = sz * fx - sx * fz;
        float uz = sx * fy - sy * fx;

        rm[rmOffset + 0] = sx;
        rm[rmOffset + 1] = ux;
        rm[rmOffset + 2] = -fx;
        rm[rmOffset + 3] = 0f;
        rm[rmOffset + 4] = sy;
        rm[rmOffset + 5] = uy;
        rm[rmOffset + 6] = -fy;
        rm[rmOffset + 7] = 0f;
        rm[rmOffset + 8] = sz;
        rm[rmOffset + 9] = uz;
        rm[rmOffset + 10] = -fz;
        rm[rmOffset + 11] = 0f;
        rm[rmOffset + 12] = 0f;
        rm[rmOffset + 13] = 0f;
        rm[rmOffset + 14] = 0f;
        rm[rmOffset + 15] = 1f;
        translateM(rm, rmOffset, -eyeX, -eyeY, -eyeZ);
    }
}
