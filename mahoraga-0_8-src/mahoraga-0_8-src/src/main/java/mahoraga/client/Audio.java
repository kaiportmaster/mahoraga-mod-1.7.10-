package mahoraga.client;

import mahoraga.MahoragaConfig;
import mahoraga.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

/** Background song while the local player is Mahoraga. */
public class Audio {
    private static class Song extends MovingSound {
        boolean wanted = true;
        private float level = 0.05F;

        Song() {
            super(new ResourceLocation("mahoraga", "song"));
            repeat = true;
            volume = 0.05F * (float) MahoragaConfig.songVolume;
            follow();
        }

        private void follow() {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer == null) return;
            xPosF = (float) mc.thePlayer.posX;
            yPosF = (float) mc.thePlayer.posY;
            zPosF = (float) mc.thePlayer.posZ;
        }

        void stop() {
            wanted = false;
            donePlaying = true;
        }

        @Override
        public void update() {
            follow();
            // Fades in over 2 s and out over 2 s.
            level = Math.max(0, Math.min(1, level + (wanted ? 0.025F : -0.025F)));
            volume = level * (float) MahoragaConfig.songVolume;
            if (!wanted && level <= 0) donePlaying = true;
        }
    }

    private static Song song;

    public static void tick(State s) {
        boolean wanted = s != null && MahoragaConfig.songVolume > 0
                && (s.phase == State.FORM || s.phase == State.SUMMON && s.phaseTicks >= 152);
        if (wanted && (song == null || !song.wanted)) {
            if (song != null) song.stop();
            song = new Song();
            Minecraft.getMinecraft().getSoundHandler().playSound(song);
        } else if (!wanted && song != null) song.wanted = false;
    }

    public static void reset() {
        if (song != null) song.stop();
        song = null;
    }
}
