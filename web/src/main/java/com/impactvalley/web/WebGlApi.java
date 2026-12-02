package com.impactvalley.web;

import com.impactvalley.mobile.GlApi;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;

/** WebGL 2.0 implementation of GlApi with recycled integer handle tables. */
public final class WebGlApi implements GlApi {
    private final JSObject gl;

    private JSObject[] shaders = new JSObject[16];
    private int shaderCount = 1;

    private JSObject[] programs = new JSObject[8];
    private int programCount = 1;

    private JSObject[] uniforms = new JSObject[32];
    private int uniformCount = 1;

    private JSObject[] vaos = new JSObject[256];
    private int[] freeVaos = new int[64];
    private int freeVaoCount;
    private int vaoCount = 1;

    private JSObject[] buffers = new JSObject[256];
    private int[] freeBuffers = new int[64];
    private int freeBufferCount;
    private int bufferCount = 1;

    private JSObject[] framebuffers = new JSObject[8];
    private int framebufferCount = 1;

    private JSObject[] renderbuffers = new JSObject[8];
    private int renderbufferCount = 1;

    private JSObject[] textures = new JSObject[8];
    private int textureCount = 1;

    public WebGlApi(JSObject gl) {
        this.gl = gl;
    }

    /** Clears all cached WebGL object handle tables after a context loss/restore cycle. */
    public void resetHandles() {
        shaders = new JSObject[16];
        shaderCount = 1;
        programs = new JSObject[8];
        programCount = 1;
        uniforms = new JSObject[32];
        uniformCount = 1;
        vaos = new JSObject[256];
        freeVaos = new int[64];
        freeVaoCount = 0;
        vaoCount = 1;
        buffers = new JSObject[256];
        freeBuffers = new int[64];
        freeBufferCount = 0;
        bufferCount = 1;
        framebuffers = new JSObject[8];
        framebufferCount = 1;
        renderbuffers = new JSObject[8];
        renderbufferCount = 1;
        textures = new JSObject[8];
        textureCount = 1;
    }

    private static JSObject[] ensureCapacity(JSObject[] array, int index) {
        if (index < array.length) return array;
        JSObject[] grown = new JSObject[array.length * 2];
        System.arraycopy(array, 0, grown, 0, array.length);
        return grown;
    }

    private static int[] ensureIntCapacity(int[] array, int index) {
        if (index < array.length) return array;
        int[] grown = new int[array.length * 2];
        System.arraycopy(array, 0, grown, 0, array.length);
        return grown;
    }

    @Override public void glClearColor(float r, float g, float b, float a) { jsClearColor(gl, r, g, b, a); }
    @Override public void glClear(int mask) { jsClear(gl, mask); }
    @Override public void glViewport(int x, int y, int width, int height) { jsViewport(gl, x, y, width, height); }
    @Override public void glEnable(int cap) { jsEnable(gl, cap); }
    @Override public void glDisable(int cap) { jsDisable(gl, cap); }
    @Override public void glBlendFunc(int sfactor, int dfactor) { jsBlendFunc(gl, sfactor, dfactor); }
    @Override public void glDepthFunc(int func) { jsDepthFunc(gl, func); }
    @Override public void glDepthMask(boolean flag) { jsDepthMask(gl, flag); }
    @Override public void glColorMask(boolean r, boolean g, boolean b, boolean a) {
        jsColorMask(gl, r, g, b, a);
    }

    @Override
    public int glCreateShader(int type) {
        JSObject shader = jsCreateShader(gl, type);
        int id = shaderCount++;
        shaders = ensureCapacity(shaders, id);
        shaders[id] = shader;
        return id;
    }

    @Override public void glShaderSource(int shader, String source) { jsShaderSource(gl, shaders[shader], source); }
    @Override public void glCompileShader(int shader) { jsCompileShader(gl, shaders[shader]); }
    @Override public boolean glGetShaderCompileStatus(int shader) { return jsGetShaderStatus(gl, shaders[shader]); }
    @Override public String glGetShaderInfoLog(int shader) { return jsGetShaderInfoLog(gl, shaders[shader]); }

    @Override
    public void glDeleteShader(int shader) {
        if (shader > 0 && shader < shaders.length && shaders[shader] != null) {
            jsDeleteShader(gl, shaders[shader]);
            shaders[shader] = null;
        }
    }

    @Override
    public int glCreateProgram() {
        JSObject program = jsCreateProgram(gl);
        int id = programCount++;
        programs = ensureCapacity(programs, id);
        programs[id] = program;
        return id;
    }

    @Override public void glAttachShader(int program, int shader) { jsAttachShader(gl, programs[program], shaders[shader]); }
    @Override public void glLinkProgram(int program) { jsLinkProgram(gl, programs[program]); }
    @Override public boolean glGetProgramLinkStatus(int program) { return jsGetProgramStatus(gl, programs[program]); }
    @Override public String glGetProgramInfoLog(int program) { return jsGetProgramInfoLog(gl, programs[program]); }
    @Override public void glUseProgram(int program) { jsUseProgram(gl, program == 0 ? null : programs[program]); }

    @Override
    public int glGetUniformLocation(int program, String name) {
        JSObject loc = jsGetUniformLocation(gl, programs[program], name);
        if (loc == null) return -1;
        int id = uniformCount++;
        uniforms = ensureCapacity(uniforms, id);
        uniforms[id] = loc;
        return id;
    }

    @Override
    public void glUniform1i(int location, int x) {
        if (location > 0) jsUniform1i(gl, uniforms[location], x);
    }

    @Override
    public void glUniform1f(int location, float x) {
        if (location > 0) jsUniform1f(gl, uniforms[location], x);
    }

    @Override
    public void glUniform3f(int location, float x, float y, float z) {
        if (location > 0) jsUniform3f(gl, uniforms[location], x, y, z);
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] value) {
        if (location > 0) jsUniformMatrix4fv(gl, uniforms[location], Float32Array.fromJavaArray(value));
    }

    @Override
    public int glGenFramebuffer() {
        JSObject fb = jsCreateFramebuffer(gl);
        int id = framebufferCount++;
        framebuffers = ensureCapacity(framebuffers, id);
        framebuffers[id] = fb;
        return id;
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer) {
        jsBindFramebuffer(gl, target, framebuffer == 0 ? null : framebuffers[framebuffer]);
    }

    @Override
    public int glCheckFramebufferStatus(int target) {
        return jsCheckFramebufferStatus(gl, target);
    }

    @Override
    public void glDeleteFramebuffer(int framebuffer) {
        if (framebuffer > 0 && framebuffer < framebuffers.length && framebuffers[framebuffer] != null) {
            jsDeleteFramebuffer(gl, framebuffers[framebuffer]);
            framebuffers[framebuffer] = null;
        }
    }

    @Override
    public int glGenRenderbuffer() {
        JSObject rb = jsCreateRenderbuffer(gl);
        int id = renderbufferCount++;
        renderbuffers = ensureCapacity(renderbuffers, id);
        renderbuffers[id] = rb;
        return id;
    }

    @Override
    public void glBindRenderbuffer(int target, int renderbuffer) {
        jsBindRenderbuffer(gl, target, renderbuffer == 0 ? null : renderbuffers[renderbuffer]);
    }

    @Override
    public void glRenderbufferStorage(int target, int internalFormat, int width, int height) {
        jsRenderbufferStorage(gl, target, internalFormat, width, height);
    }

    @Override
    public void glFramebufferRenderbuffer(int target, int attachment, int renderbufferTarget, int renderbuffer) {
        jsFramebufferRenderbuffer(gl, target, attachment, renderbufferTarget,
                renderbuffer == 0 ? null : renderbuffers[renderbuffer]);
    }

    @Override
    public void glDeleteRenderbuffer(int renderbuffer) {
        if (renderbuffer > 0 && renderbuffer < renderbuffers.length && renderbuffers[renderbuffer] != null) {
            jsDeleteRenderbuffer(gl, renderbuffers[renderbuffer]);
            renderbuffers[renderbuffer] = null;
        }
    }

    @Override
    public int glGenTexture() {
        JSObject tex = jsCreateTexture(gl);
        int id = textureCount++;
        textures = ensureCapacity(textures, id);
        textures[id] = tex;
        return id;
    }

    @Override
    public void glActiveTexture(int texture) {
        jsActiveTexture(gl, texture);
    }

    @Override
    public void glBindTexture(int target, int texture) {
        jsBindTexture(gl, target, texture == 0 ? null : textures[texture]);
    }

    @Override
    public void glTexImage2DEmpty(int target, int level, int internalFormat, int width, int height,
                                  int format, int type) {
        jsTexImage2DEmpty(gl, target, level, internalFormat, width, height, format, type);
    }

    @Override
    public void glTexParameteri(int target, int pname, int param) {
        jsTexParameteri(gl, target, pname, param);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textarget, int texture, int level) {
        jsFramebufferTexture2D(gl, target, attachment, textarget,
                texture == 0 ? null : textures[texture], level);
    }

    @Override
    public void glDeleteTexture(int texture) {
        if (texture > 0 && texture < textures.length && textures[texture] != null) {
            jsDeleteTexture(gl, textures[texture]);
            textures[texture] = null;
        }
    }

    @Override
    public int glGenVertexArray() {
        JSObject vao = jsCreateVertexArray(gl);
        int id = freeVaoCount > 0 ? freeVaos[--freeVaoCount] : vaoCount++;
        vaos = ensureCapacity(vaos, id);
        vaos[id] = vao;
        return id;
    }

    @Override
    public void glBindVertexArray(int vao) {
        jsBindVertexArray(gl, vao == 0 ? null : vaos[vao]);
    }

    @Override
    public void glDeleteVertexArray(int vao) {
        if (vao > 0 && vao < vaos.length && vaos[vao] != null) {
            jsDeleteVertexArray(gl, vaos[vao]);
            vaos[vao] = null;
            freeVaos = ensureIntCapacity(freeVaos, freeVaoCount);
            freeVaos[freeVaoCount++] = vao;
        }
    }

    @Override
    public int glGenBuffer() {
        JSObject buffer = jsCreateBuffer(gl);
        int id = freeBufferCount > 0 ? freeBuffers[--freeBufferCount] : bufferCount++;
        buffers = ensureCapacity(buffers, id);
        buffers[id] = buffer;
        return id;
    }

    @Override
    public void glBindBuffer(int target, int vbo) {
        jsBindBuffer(gl, target, vbo == 0 ? null : buffers[vbo]);
    }

    @Override
    public void glDeleteBuffer(int vbo) {
        if (vbo > 0 && vbo < buffers.length && buffers[vbo] != null) {
            jsDeleteBuffer(gl, buffers[vbo]);
            buffers[vbo] = null;
            freeBuffers = ensureIntCapacity(freeBuffers, freeBufferCount);
            freeBuffers[freeBufferCount++] = vbo;
        }
    }

    @Override
    public void glBufferDataEmpty(int target, int byteSize, int usage) {
        jsBufferDataSize(gl, target, byteSize, usage);
    }

    @Override
    public void glBufferDataFloats(int target, float[] data, int floatCount, int usage) {
        jsBufferDataFloats(gl, target, Float32Array.fromJavaArray(data), floatCount, usage);
    }

    @Override
    public void glBufferSubDataFloats(int target, int byteOffset, float[] data, int floatCount) {
        jsBufferSubDataFloats(gl, target, byteOffset, Float32Array.fromJavaArray(data), floatCount);
    }

    @Override public void glEnableVertexAttribArray(int index) { jsEnableVertexAttribArray(gl, index); }
    @Override public void glVertexAttribPointer(int index, int size, int type, boolean normalized,
                                                int strideBytes, int offsetBytes) {
        jsVertexAttribPointer(gl, index, size, type, normalized, strideBytes, offsetBytes);
    }
    @Override public void glDrawArrays(int mode, int first, int count) { jsDrawArrays(gl, mode, first, count); }

    @JSBody(params = {"gl", "r", "g", "b", "a"}, script = "gl.clearColor(r, g, b, a);")
    private static native void jsClearColor(JSObject gl, float r, float g, float b, float a);

    @JSBody(params = {"gl", "mask"}, script = "gl.clear(mask);")
    private static native void jsClear(JSObject gl, int mask);

    @JSBody(params = {"gl", "x", "y", "w", "h"}, script = "gl.viewport(x, y, w, h);")
    private static native void jsViewport(JSObject gl, int x, int y, int w, int h);

    @JSBody(params = {"gl", "cap"}, script = "gl.enable(cap);")
    private static native void jsEnable(JSObject gl, int cap);

    @JSBody(params = {"gl", "cap"}, script = "gl.disable(cap);")
    private static native void jsDisable(JSObject gl, int cap);

    @JSBody(params = {"gl", "s", "d"}, script = "gl.blendFunc(s, d);")
    private static native void jsBlendFunc(JSObject gl, int s, int d);

    @JSBody(params = {"gl", "func"}, script = "gl.depthFunc(func);")
    private static native void jsDepthFunc(JSObject gl, int func);

    @JSBody(params = {"gl", "flag"}, script = "gl.depthMask(flag);")
    private static native void jsDepthMask(JSObject gl, boolean flag);

    @JSBody(params = {"gl", "r", "g", "b", "a"}, script = "gl.colorMask(r, g, b, a);")
    private static native void jsColorMask(JSObject gl, boolean r, boolean g, boolean b, boolean a);

    @JSBody(params = {"gl", "type"}, script = "return gl.createShader(type);")
    private static native JSObject jsCreateShader(JSObject gl, int type);

    @JSBody(params = {"gl", "shader", "src"}, script = "gl.shaderSource(shader, src);")
    private static native void jsShaderSource(JSObject gl, JSObject shader, String src);

    @JSBody(params = {"gl", "shader"}, script = "gl.compileShader(shader);")
    private static native void jsCompileShader(JSObject gl, JSObject shader);

    @JSBody(params = {"gl", "shader"}, script = "return Boolean(gl.getShaderParameter(shader, gl.COMPILE_STATUS));")
    private static native boolean jsGetShaderStatus(JSObject gl, JSObject shader);

    @JSBody(params = {"gl", "shader"}, script = "return gl.getShaderInfoLog(shader) || '';")
    private static native String jsGetShaderInfoLog(JSObject gl, JSObject shader);

    @JSBody(params = {"gl", "shader"}, script = "gl.deleteShader(shader);")
    private static native void jsDeleteShader(JSObject gl, JSObject shader);

    @JSBody(params = {"gl"}, script = "return gl.createProgram();")
    private static native JSObject jsCreateProgram(JSObject gl);

    @JSBody(params = {"gl", "program", "shader"}, script = "gl.attachShader(program, shader);")
    private static native void jsAttachShader(JSObject gl, JSObject program, JSObject shader);

    @JSBody(params = {"gl", "program"}, script = "gl.linkProgram(program);")
    private static native void jsLinkProgram(JSObject gl, JSObject program);

    @JSBody(params = {"gl", "program"}, script = "return Boolean(gl.getProgramParameter(program, gl.LINK_STATUS));")
    private static native boolean jsGetProgramStatus(JSObject gl, JSObject program);

    @JSBody(params = {"gl", "program"}, script = "return gl.getProgramInfoLog(program) || '';")
    private static native String jsGetProgramInfoLog(JSObject gl, JSObject program);

    @JSBody(params = {"gl", "program"}, script = "gl.useProgram(program);")
    private static native void jsUseProgram(JSObject gl, JSObject program);

    @JSBody(params = {"gl", "program", "name"}, script = "return gl.getUniformLocation(program, name);")
    private static native JSObject jsGetUniformLocation(JSObject gl, JSObject program, String name);

    @JSBody(params = {"gl", "loc", "x"}, script = "gl.uniform1f(loc, x);")
    private static native void jsUniform1f(JSObject gl, JSObject loc, float x);

    @JSBody(params = {"gl", "loc", "x", "y", "z"}, script = "gl.uniform3f(loc, x, y, z);")
    private static native void jsUniform3f(JSObject gl, JSObject loc, float x, float y, float z);

    @JSBody(params = {"gl", "loc", "mat"}, script = "gl.uniformMatrix4fv(loc, false, mat);")
    private static native void jsUniformMatrix4fv(JSObject gl, JSObject loc, Float32Array mat);

    @JSBody(params = {"gl"}, script = "return gl.createVertexArray();")
    private static native JSObject jsCreateVertexArray(JSObject gl);

    @JSBody(params = {"gl", "vao"}, script = "gl.bindVertexArray(vao);")
    private static native void jsBindVertexArray(JSObject gl, JSObject vao);

    @JSBody(params = {"gl", "vao"}, script = "gl.deleteVertexArray(vao);")
    private static native void jsDeleteVertexArray(JSObject gl, JSObject vao);

    @JSBody(params = {"gl"}, script = "return gl.createBuffer();")
    private static native JSObject jsCreateBuffer(JSObject gl);

    @JSBody(params = {"gl", "target", "buf"}, script = "gl.bindBuffer(target, buf);")
    private static native void jsBindBuffer(JSObject gl, int target, JSObject buf);

    @JSBody(params = {"gl", "buf"}, script = "gl.deleteBuffer(buf);")
    private static native void jsDeleteBuffer(JSObject gl, JSObject buf);

    @JSBody(params = {"gl", "target", "size", "usage"}, script = "gl.bufferData(target, size, usage);")
    private static native void jsBufferDataSize(JSObject gl, int target, int size, int usage);

    @JSBody(params = {"gl", "target", "data", "count", "usage"},
            script = "gl.bufferData(target, data, usage, 0, count);")
    private static native void jsBufferDataFloats(JSObject gl, int target, Float32Array data,
                                                  int count, int usage);

    @JSBody(params = {"gl", "target", "byteOffset", "data", "count"},
            script = "gl.bufferSubData(target, byteOffset, data, 0, count);")
    private static native void jsBufferSubDataFloats(JSObject gl, int target, int byteOffset,
                                                     Float32Array data, int count);

    @JSBody(params = {"gl", "index"}, script = "gl.enableVertexAttribArray(index);")
    private static native void jsEnableVertexAttribArray(JSObject gl, int index);

    @JSBody(params = {"gl", "index", "size", "type", "norm", "stride", "offset"},
            script = "gl.vertexAttribPointer(index, size, type, norm, stride, offset);")
    private static native void jsVertexAttribPointer(JSObject gl, int index, int size, int type,
                                                     boolean norm, int stride, int offset);

    @JSBody(params = {"gl", "mode", "first", "count"}, script = "gl.drawArrays(mode, first, count);")
    private static native void jsDrawArrays(JSObject gl, int mode, int first, int count);

    @JSBody(params = {"gl", "loc", "x"}, script = "gl.uniform1i(loc, x);")
    private static native void jsUniform1i(JSObject gl, JSObject loc, int x);

    @JSBody(params = {"gl"}, script = "return gl.createFramebuffer();")
    private static native JSObject jsCreateFramebuffer(JSObject gl);

    @JSBody(params = {"gl", "target", "fb"}, script = "gl.bindFramebuffer(target, fb);")
    private static native void jsBindFramebuffer(JSObject gl, int target, JSObject fb);

    @JSBody(params = {"gl", "target"}, script = "return gl.checkFramebufferStatus(target);")
    private static native int jsCheckFramebufferStatus(JSObject gl, int target);

    @JSBody(params = {"gl", "fb"}, script = "gl.deleteFramebuffer(fb);")
    private static native void jsDeleteFramebuffer(JSObject gl, JSObject fb);

    @JSBody(params = {"gl"}, script = "return gl.createRenderbuffer();")
    private static native JSObject jsCreateRenderbuffer(JSObject gl);

    @JSBody(params = {"gl", "target", "rb"}, script = "gl.bindRenderbuffer(target, rb);")
    private static native void jsBindRenderbuffer(JSObject gl, int target, JSObject rb);

    @JSBody(params = {"gl", "target", "fmt", "w", "h"}, script = "gl.renderbufferStorage(target, fmt, w, h);")
    private static native void jsRenderbufferStorage(JSObject gl, int target, int fmt, int w, int h);

    @JSBody(params = {"gl", "target", "att", "rbt", "rb"}, script = "gl.framebufferRenderbuffer(target, att, rbt, rb);")
    private static native void jsFramebufferRenderbuffer(JSObject gl, int target, int att, int rbt, JSObject rb);

    @JSBody(params = {"gl", "rb"}, script = "gl.deleteRenderbuffer(rb);")
    private static native void jsDeleteRenderbuffer(JSObject gl, JSObject rb);

    @JSBody(params = {"gl"}, script = "return gl.createTexture();")
    private static native JSObject jsCreateTexture(JSObject gl);

    @JSBody(params = {"gl", "unit"}, script = "gl.activeTexture(unit);")
    private static native void jsActiveTexture(JSObject gl, int unit);

    @JSBody(params = {"gl", "target", "tex"}, script = "gl.bindTexture(target, tex);")
    private static native void jsBindTexture(JSObject gl, int target, JSObject tex);

    @JSBody(params = {"gl", "target", "lvl", "ifmt", "w", "h", "fmt", "type"},
            script = "gl.texImage2D(target, lvl, ifmt, w, h, 0, fmt, type, null);")
    private static native void jsTexImage2DEmpty(JSObject gl, int target, int lvl, int ifmt,
                                                 int w, int h, int fmt, int type);

    @JSBody(params = {"gl", "target", "pname", "param"}, script = "gl.texParameteri(target, pname, param);")
    private static native void jsTexParameteri(JSObject gl, int target, int pname, int param);

    @JSBody(params = {"gl", "target", "att", "tt", "tex", "lvl"},
            script = "gl.framebufferTexture2D(target, att, tt, tex, lvl);")
    private static native void jsFramebufferTexture2D(JSObject gl, int target, int att, int tt,
                                                      JSObject tex, int lvl);

    @JSBody(params = {"gl", "tex"}, script = "gl.deleteTexture(tex);")
    private static native void jsDeleteTexture(JSObject gl, JSObject tex);
}
