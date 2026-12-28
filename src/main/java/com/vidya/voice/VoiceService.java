package com.vidya.voice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidya.config.VidyaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;

/**
 * Offline speech-to-text with Vosk (Kaldi). Audio never leaves the laptop,
 * the same promise the text side makes.
 */
@Service
public class VoiceService {

    private static final Logger log = LoggerFactory.getLogger(VoiceService.class);

    private final VidyaProperties props;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile Model model;
    private volatile String error;

    public VoiceService(VidyaProperties props) {
        this.props = props;
    }

    public boolean available() {
        return new File(props.voskModelPath(), "am").isDirectory() || new File(props.voskModelPath(), "conf").isDirectory();
    }

    public String error() {
        return error;
    }

    private Model model() throws Exception {
        if (model == null) {
            synchronized (this) {
                if (model == null) {
                    try {
                        LibVosk.setLogLevel(LogLevel.WARNINGS);
                        model = new Model(props.voskModelPath());
                        log.info("Loaded Vosk speech model from {}", props.voskModelPath());
                    } catch (Throwable t) {
                        error = t.getMessage();
                        throw new Exception("Could not load speech model: " + t.getMessage(), t);
                    }
                }
            }
        }
        return model;
    }

    /** Expects a WAV file with 16-bit mono PCM (the browser sends 16 kHz). */
    public String transcribe(byte[] wav) throws Exception {
        if (!available()) throw new IllegalStateException("Speech model not installed. Run ./setup.sh to download it.");
        try (InputStream in = new BufferedInputStream(new ByteArrayInputStream(wav));
             AudioInputStream audio = AudioSystem.getAudioInputStream(in)) {
            AudioFormat f = audio.getFormat();
            if (f.getChannels() != 1 || f.getSampleSizeInBits() != 16 || f.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                throw new IllegalArgumentException("Audio must be 16-bit mono PCM WAV, got " + f);
            }
            try (Recognizer rec = new Recognizer(model(), f.getSampleRate())) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = audio.read(buf)) >= 0) {
                    if (n > 0) rec.acceptWaveForm(buf, n);
                }
                return mapper.readTree(rec.getFinalResult()).path("text").asText("").strip();
            }
        }
    }
}
