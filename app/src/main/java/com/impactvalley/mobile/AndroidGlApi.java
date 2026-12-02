package com.impactvalley.mobile;

import android.opengl.GLES30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Android OpenGL ES 3.0 implementation of GlApi. */
public final class AndroidGlApi implements GlApi {
    private FloatBuffer scratch;

    private FloatBuffer stageFloats(float[] data, int floatCount) {
        if (scratch == null || scratch.capacity() < floatCount) {
            scratch = ByteBuffer.allocateDirect(floatCount * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
        scratch.clear();
        scratch.put(data, 0, floatCount);
        scratch.flip();
        return scratch;
    }

    @Override public void glClearColor(float r, float g, float b, float a) { GLES30.glClearColor(r, g, b, a); }
    @Override public void glClear(int mask) { GLES30.glClear(mask); }
    @Override public void glViewport(int x, int y, int width, int height) { GLES30.glViewport(x, y, width, height); }
    @Override public void glEnable(int cap) { GLES30.glEnable(cap); }
    @Override public void glDisable(int cap) { GLES30.glDisable(cap); }
    @Override public void glBlendFunc(int sfactor, int dfactor) { GLES30.glBlendFunc(sfactor, dfactor); }
    @Override public void glDepthFunc(int func) { GLES30.glDepthFunc(func); }
    @Override public void glDepthMask(boolean flag) { GLES30.glDepthMask(flag); }
    @Override public void glColorMask(boolean r, boolean g, boolean b, boolean a) {
        GLES30.glColorMask(r, g, b, a);
    }

    @Override public int glCreateShader(int type) { return GLES30.glCreateShader(type); }
    @Override public void glShaderSource(int shader, String source) { GLES30.glShaderSource(shader, source); }
    @Override public void glCompileShader(int shader) { GLES30.glCompileShader(shader); }
    @Override public boolean glGetShaderCompileStatus(int shader) {
        int[] ok = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0);
        return ok[0] != 0;
    }
    @Override public String glGetShaderInfoLog(int shader) { return GLES30.glGetShaderInfoLog(shader); }
    @Override public void glDeleteShader(int shader) { GLES30.glDeleteShader(shader); }

    @Override public int glCreateProgram() { return GLES30.glCreateProgram(); }
    @Override public void glAttachShader(int program, int shader) { GLES30.glAttachShader(program, shader); }
    @Override public void glLinkProgram(int program) { GLES30.glLinkProgram(program); }
    @Override public boolean glGetProgramLinkStatus(int program) {
        int[] ok = new int[1];
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, ok, 0);
        return ok[0] != 0;
    }
    @Override public String glGetProgramInfoLog(int program) { return GLES30.glGetProgramInfoLog(program); }
    @Override public void glUseProgram(int program) { GLES30.glUseProgram(program); }

    @Override public int glGetUniformLocation(int program, String name) { return GLES30.glGetUniformLocation(program, name); }
    @Override public void glUniform1i(int location, int x) { GLES30.glUniform1i(location, x); }
    @Override public void glUniform1f(int location, float x) { GLES30.glUniform1f(location, x); }
    @Override public void glUniform3f(int location, float x, float y, float z) { GLES30.glUniform3f(location, x, y, z); }
    @Override public void glUniformMatrix4fv(int location, float[] value) {
        GLES30.glUniformMatrix4fv(location, 1, false, value, 0);
    }

    @Override public int glGenFramebuffer() {
        int[] ids = new int[1];
        GLES30.glGenFramebuffers(1, ids, 0);
        return ids[0];
    }
    @Override public void glBindFramebuffer(int target, int framebuffer) { GLES30.glBindFramebuffer(target, framebuffer); }
    @Override public int glCheckFramebufferStatus(int target) { return GLES30.glCheckFramebufferStatus(target); }
    @Override public void glDeleteFramebuffer(int framebuffer) { GLES30.glDeleteFramebuffers(1, new int[]{framebuffer}, 0); }

    @Override public int glGenRenderbuffer() {
        int[] ids = new int[1];
        GLES30.glGenRenderbuffers(1, ids, 0);
        return ids[0];
    }
    @Override public void glBindRenderbuffer(int target, int renderbuffer) { GLES30.glBindRenderbuffer(target, renderbuffer); }
    @Override public void glRenderbufferStorage(int target, int internalFormat, int width, int height) {
        GLES30.glRenderbufferStorage(target, internalFormat, width, height);
    }
    @Override public void glFramebufferRenderbuffer(int target, int attachment, int renderbufferTarget, int renderbuffer) {
        GLES30.glFramebufferRenderbuffer(target, attachment, renderbufferTarget, renderbuffer);
    }
    @Override public void glDeleteRenderbuffer(int renderbuffer) { GLES30.glDeleteRenderbuffers(1, new int[]{renderbuffer}, 0); }

    @Override public int glGenTexture() {
        int[] ids = new int[1];
        GLES30.glGenTextures(1, ids, 0);
        return ids[0];
    }
    @Override public void glActiveTexture(int texture) { GLES30.glActiveTexture(texture); }
    @Override public void glBindTexture(int target, int texture) { GLES30.glBindTexture(target, texture); }
    @Override public void glTexImage2DEmpty(int target, int level, int internalFormat, int width, int height,
                                            int format, int type) {
        GLES30.glTexImage2D(target, level, internalFormat, width, height, 0, format, type, null);
    }
    @Override public void glTexParameteri(int target, int pname, int param) { GLES30.glTexParameteri(target, pname, param); }
    @Override public void glFramebufferTexture2D(int target, int attachment, int textarget, int texture, int level) {
        GLES30.glFramebufferTexture2D(target, attachment, textarget, texture, level);
    }
    @Override public void glDeleteTexture(int texture) { GLES30.glDeleteTextures(1, new int[]{texture}, 0); }

    @Override public int glGenVertexArray() {
        int[] ids = new int[1];
        GLES30.glGenVertexArrays(1, ids, 0);
        return ids[0];
    }
    @Override public void glBindVertexArray(int vao) { GLES30.glBindVertexArray(vao); }
    @Override public void glDeleteVertexArray(int vao) { GLES30.glDeleteVertexArrays(1, new int[]{vao}, 0); }

    @Override public int glGenBuffer() {
        int[] ids = new int[1];
        GLES30.glGenBuffers(1, ids, 0);
        return ids[0];
    }
    @Override public void glBindBuffer(int target, int vbo) { GLES30.glBindBuffer(target, vbo); }
    @Override public void glDeleteBuffer(int vbo) { GLES30.glDeleteBuffers(1, new int[]{vbo}, 0); }
    @Override public void glBufferDataEmpty(int target, int byteSize, int usage) {
        GLES30.glBufferData(target, byteSize, null, usage);
    }
    @Override public void glBufferDataFloats(int target, float[] data, int floatCount, int usage) {
        GLES30.glBufferData(target, floatCount * 4, stageFloats(data, floatCount), usage);
    }
    @Override public void glBufferSubDataFloats(int target, int byteOffset, float[] data, int floatCount) {
        GLES30.glBufferSubData(target, byteOffset, floatCount * 4, stageFloats(data, floatCount));
    }

    @Override public void glEnableVertexAttribArray(int index) { GLES30.glEnableVertexAttribArray(index); }
    @Override public void glVertexAttribPointer(int index, int size, int type, boolean normalized,
                                                int strideBytes, int offsetBytes) {
        GLES30.glVertexAttribPointer(index, size, type, normalized, strideBytes, offsetBytes);
    }
    @Override public void glDrawArrays(int mode, int first, int count) { GLES30.glDrawArrays(mode, first, count); }
}
