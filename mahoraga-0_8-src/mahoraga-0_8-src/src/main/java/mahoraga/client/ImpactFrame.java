package mahoraga.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/** Turns the finished world image into the black and white frames of the World Slash. */
public class ImpactFrame {
    private static int program, texture;
    private static boolean failed;

    private static final String SOURCE = "#version 110\n"
            + "uniform sampler2D tex; uniform float inverted;\n"
            + "void main() {\n"
            + "  float l = dot(texture2D(tex, gl_TexCoord[0].st).rgb, vec3(0.299, 0.587, 0.114));\n"
            + "  float v = step(0.42, l);\n"
            + "  if (inverted > 0.5) v = 1.0 - v;\n"
            + "  gl_FragColor = vec4(v, v, v, 1.0);\n"
            + "}\n";

    private static boolean ready() {
        if (failed) return false;
        if (program != 0) return true;
        if (!GLContext.getCapabilities().OpenGL20) {
            failed = true;
            return false;
        }
        int shader = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(shader, SOURCE);
        GL20.glCompileShader(shader);
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, shader);
        GL20.glLinkProgram(p);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            failed = true;
            return false;
        }
        program = p;
        texture = GL11.glGenTextures();
        return true;
    }

    /** Returns false if this graphics card cannot do it. Call while drawing the overlay. */
    public static boolean draw(int width, int height, boolean inverted) {
        if (!ready()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, 0, 0, mc.displayWidth, mc.displayHeight, 0);
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "tex"), 0);
        GL20.glUniform1f(GL20.glGetUniformLocation(program, "inverted"), inverted ? 1F : 0F);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(0, height);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(width, height);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(width, 0);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(0, 0);
        GL11.glEnd();
        GL20.glUseProgram(0);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        return true;
    }
}
