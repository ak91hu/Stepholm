package codeworld.audio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes every catalog sound to {@code <dir>/<id>.wav}. */
public final class GenerateSfx {

    private GenerateSfx() {
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "assets/sfx");
        Files.createDirectories(dir);
        long bytes = 0;
        for (SfxRecipe r : SfxCatalog.all()) {
            byte[] wav = WavWriter.toWav(SfxSynth.render(r), SfxSynth.RATE);
            Files.write(dir.resolve(r.id() + ".wav"), wav);
            bytes += wav.length;
        }
        System.out.println("Generated " + SfxCatalog.all().size() + " sounds, " + bytes + " bytes in " + dir);
    }
}
