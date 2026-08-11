package ai.suno.studio.generation.audio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

public class MasteringChainTest {

    private final MasteringChain chain = new MasteringChain();

    @Test
    public void normalisesQuietAudioUpToTheCeiling() {
        short[] quiet = sine(2048, 0.05d);
        short[] mastered = chain.master(quiet);
        double peak = WaveformStatistics.of(mastered).peakDbfs();
        assertTrue("peak was " + peak, peak > -2.0d && peak <= 0.0d);
    }

    @Test
    public void limiterTamesHotAudio() {
        short[] hot = sine(2048, 1.0d);
        short[] mastered = chain.master(hot);
        assertTrue(WaveformStatistics.of(mastered).peakDbfs() <= 0.0d);
    }

    @Test
    public void removesDcOffset() {
        short[] offset = new short[512];
        for (int i = 0; i < offset.length; i++) {
            offset[i] = (short) (4000 + (i % 2 == 0 ? 100 : -100));
        }
        short[] centered = chain.removeDcOffset(offset);
        long sum = 0L;
        for (int i = 0; i < centered.length; i++) {
            sum += centered[i];
        }
        assertTrue(Math.abs(sum / centered.length) <= 1L);
    }

    @Test
    public void silenceIsLeftAlone() {
        short[] silence = new short[128];
        assertTrue(WaveformStatistics.of(chain.master(silence)).isSilent());
    }

    @Test
    public void mixerSumsStemsWithoutClipping() {
        Map<String, short[]> stems = new LinkedHashMap<String, short[]>();
        stems.put("drums", sine(1024, 0.5d));
        stems.put("bass", sine(1024, 0.5d));
        short[] mix = new StemMixer().withGain("drums", 1.0d).withGain("bass", 1.0d).mix(stems);
        assertEquals(1024, mix.length);
        assertEquals(0, WaveformStatistics.of(mix).clippedSamples());
    }

    @Test
    public void emptyMixIsEmpty() {
        assertEquals(0, new StemMixer().mix(new LinkedHashMap<String, short[]>()).length);
    }

    @Test
    public void statisticsEstimateFrequency() {
        short[] samples = sine(44100, 0.5d);
        WaveformStatistics statistics = WaveformStatistics.of(samples);
        double estimated = statistics.estimatedFrequency(44100, samples.length);
        assertTrue("estimated " + estimated, estimated > 200.0d && estimated < 250.0d);
    }

    private static short[] sine(int length, double amplitude) {
        short[] samples = new short[length];
        for (int i = 0; i < length; i++) {
            samples[i] = (short) (Math.sin(2 * Math.PI * 220.0d * i / 44100.0d) * amplitude * Short.MAX_VALUE);
        }
        return samples;
    }
}
