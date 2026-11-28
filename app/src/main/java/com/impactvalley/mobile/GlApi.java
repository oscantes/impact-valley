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
    int GL_SRC_ALPHA = 0x0302;
    int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    int GL_COLOR_BUFFER_BIT = 0x00004000;
    int GL_DEPTH_BUFFER_BIT = 0x00000100;

    void glClearColor(float r, float g, float b, float a);
    void glClear(int mask);
    void glViewport(int x, int y, int width, int height);
    void glEnable(int cap);
    void glDisable(int cap);
    void glBlendFunc(int sfactor, int dfactor);
    void glDepthFunc(int func);
    void glDepthMask(boolean flag);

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
    void glUniform1f(int location, float x);
    void glUniform3f(int location, float x, float y, float z);
    void glUniformMatrix4fv(int location, float[] value);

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
