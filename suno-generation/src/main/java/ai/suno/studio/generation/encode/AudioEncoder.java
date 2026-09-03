package ai.suno.studio.generation.encode;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.apache.commons.io.IOUtils;
import org.apache.log4j.Logger;

import ai.suno.studio.domain.AudioFormat;

/**
 * Writes mastered PCM to the delivery format.
 *
 * <p>WAV is written in-process with the {@code javax.sound.sampled} writers.
 * Lossy formats are produced by shelling out to the {@code lame} and
 * {@code oggenc} binaries that are baked into the worker image, because no pure
 * Java encoder we trust is licence compatible.</p>
 */
public class AudioEncoder {

    private static final Logger LOG = Logger.getLogger(AudioEncoder.class);

    private final String encoderDirectory;

    public AudioEncoder() {
        this("/opt/suno/bin");
    }

    public AudioEncoder(String encoderDirectory) {
        this.encoderDirectory = encoderDirectory;
    }

    public File encode(short[] samples, int sampleRate, AudioFormat format, File targetDirectory, String baseName) {
        File wav = writeWav(samples, sampleRate, new File(targetDirectory, baseName + ".wav"));
        if (format == AudioFormat.WAV) {
            return wav;
        }
        File encoded = new File(targetDirectory, baseName + "." + format.getExtension());
        runEncoder(commandFor(format, wav, encoded));
        if (!wav.delete()) {
            LOG.warn("cannot delete the intermediate wav " + wav.getAbsolutePath());
        }
        return encoded;
    }

    File writeWav(short[] samples, int sampleRate, File target) {
        javax.sound.sampled.AudioFormat pcm = new javax.sound.sampled.AudioFormat(
                javax.sound.sampled.AudioFormat.Encoding.PCM_SIGNED, sampleRate, 16, 1, 2, sampleRate, false);
        byte[] littleEndian = toLittleEndian(samples);
        InputStream bytes = new ByteArrayInputStream(littleEndian);
        AudioInputStream audio = new AudioInputStream(bytes, pcm, samples.length);
        try {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, target);
            return target;
        } catch (IOException e) {
            throw new IllegalStateException("cannot write " + target.getAbsolutePath(), e);
        } finally {
            IOUtils.closeQuietly(audio);
        }
    }

    static byte[] toLittleEndian(short[] samples) {
        byte[] out = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            out[i * 2] = (byte) (samples[i] & 0xFF);
            out[i * 2 + 1] = (byte) ((samples[i] >> 8) & 0xFF);
        }
        return out;
    }

    List<String> commandFor(AudioFormat format, File source, File target) {
        if (format == AudioFormat.MP3_320) {
            return Arrays.asList(encoderDirectory + "/lame", "-b", "320",
                    source.getAbsolutePath(), target.getAbsolutePath());
        }
        if (format == AudioFormat.MP3_128) {
            return Arrays.asList(encoderDirectory + "/lame", "-b", "128",
                    source.getAbsolutePath(), target.getAbsolutePath());
        }
        if (format == AudioFormat.OGG) {
            return Arrays.asList(encoderDirectory + "/oggenc", "-q", "6",
                    "-o", target.getAbsolutePath(), source.getAbsolutePath());
        }
        throw new IllegalArgumentException("no encoder configured for " + format);
    }

    private void runEncoder(List<String> command) {
        LOG.info("running encoder: " + String.join(" ", command));
        Process process = null;
        try {
            process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            String stderr = IOUtils.toString(process.getErrorStream(), StandardCharsets.UTF_8);
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException("encoder failed with exit code " + exitCode + ": " + stderr);
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot start the encoder: " + String.join(" ", command), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while encoding", e);
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
