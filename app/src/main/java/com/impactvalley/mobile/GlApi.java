package com.impactvalley.mobile;

/** Minimal OpenGL ES 3.0 / WebGL 2.0 subset shared by Android and Web builds. */
public interface GlApi {
    int GL_ARRAY_BUFFER = 0x8892;
    int GL_STATIC_DRAW = 0x88E4;
    int GL_DYNAMIC_DRAW = 0x88E8;
    int GL_FLOAT = 0x1406;
    int GL_TRIANGLES = 0x0004;
    int GL_VERTEX_SHADER = 0x8B31;
    int GL_FRAGMENT_SHADER = 0x8B30;
    int GL_DEPTH_TEST = 0x0B71;
    int GL_CULL_FACE = 0x0B44;
    int GL_BLEND = 0x0BE2;
    int GL_LEQUAL = 0x0203;
    int GL_ONE = 1;
    int GL_SRC_ALPHA = 0x0302;
    int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    int GL_COLOR_BUFFER_BIT = 0x00004000;
    int GL_DEPTH_BUFFER_BIT = 0x00000100;
    int GL_FRAMEBUFFER = 0x8D40;
    int GL_RENDERBUFFER = 0x8D41;
    int GL_COLOR_ATTACHMENT0 = 0x8CE0;
    int GL_DEPTH_ATTACHMENT = 0x8D00;
    int GL_DEPTH_COMPONENT16 = 0x81A5;
    int GL_FRAMEBUFFER_COMPLETE = 0x8CD5;
    int GL_TEXTURE_2D = 0x0DE1;
    int GL_TEXTURE0 = 0x84C0;
    int GL_RGBA = 0x1908;
    int GL_UNSIGNED_BYTE = 0x1401;
    int GL_TEXTURE_MIN_FILTER = 0x2801;
    int GL_TEXTURE_MAG_FILTER = 0x2800;
    int GL_TEXTURE_WRAP_S = 0x2802;
    int GL_TEXTURE_WRAP_T = 0x2803;
    int GL_LINEAR = 0x2601;
    int GL_CLAMP_TO_EDGE = 0x812F;

    void glClearColor(float r, float g, float b, float a);
    void glClear(int mask);
    void glViewport(int x, int y, int width, int height);
    void glEnable(int cap);
    void glDisable(int cap);
    void glBlendFunc(int sfactor, int dfactor);
    void glDepthFunc(int func);
    void glDepthMask(boolean flag);
    void glColorMask(boolean r, boolean g, boolean b, boolean a);

    int glCreateShader(int type);
    void glShaderSource(int shader, String source);
    void glCompileShader(int shader);
    boolean glGetShaderCompileStatus(int shader);
    String glGetShaderInfoLog(int shader);
    void glDeleteShader(int shader);

    int glCreateProgram();
    void glAttachShader(int program, int shader);
    void glLinkProgram(int program);
    boolean glGetProgramLinkStatus(int program);
    String glGetProgramInfoLog(int program);
    void glUseProgram(int program);

    int glGetUniformLocation(int program, String name);
    void glUniform1i(int location, int x);
    void glUniform1f(int location, float x);
    void glUniform3f(int location, float x, float y, float z);
    void glUniformMatrix4fv(int location, float[] value);

    int glGenFramebuffer();
    void glBindFramebuffer(int target, int framebuffer);
    int glCheckFramebufferStatus(int target);
    void glDeleteFramebuffer(int framebuffer);

    int glGenRenderbuffer();
    void glBindRenderbuffer(int target, int renderbuffer);
    void glRenderbufferStorage(int target, int internalFormat, int width, int height);
    void glFramebufferRenderbuffer(int target, int attachment, int renderbufferTarget, int renderbuffer);
    void glDeleteRenderbuffer(int renderbuffer);

    int glGenTexture();
    void glActiveTexture(int texture);
    void glBindTexture(int target, int texture);
    void glTexImage2DEmpty(int target, int level, int internalFormat, int width, int height,
                           int format, int type);
    void glTexParameteri(int target, int pname, int param);
    void glFramebufferTexture2D(int target, int attachment, int textarget, int texture, int level);
    void glDeleteTexture(int texture);

    int glGenVertexArray();
    void glBindVertexArray(int vao);
    void glDeleteVertexArray(int vao);

    int glGenBuffer();
    void glBindBuffer(int target, int vbo);
    void glDeleteBuffer(int vbo);
    void glBufferDataEmpty(int target, int byteSize, int usage);
    void glBufferDataFloats(int target, float[] data, int floatCount, int usage);
    void glBufferSubDataFloats(int target, int byteOffset, float[] data, int floatCount);

    void glEnableVertexAttribArray(int index);
    void glVertexAttribPointer(int index, int size, int type, boolean normalized,
                               int strideBytes, int offsetBytes);
    void glDrawArrays(int mode, int first, int count);
}
