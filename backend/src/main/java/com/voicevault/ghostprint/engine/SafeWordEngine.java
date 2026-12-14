package com.voicevault.ghostprint.engine;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

/**
 * Out-of-Band RFC 6238 Rolling Family Safe-Word & Silent Duress Engine.
 * - AES-256-GCM encryption for per-circle master secrets stored in MySQL.
 * - HmacSHA256 rolling time-step Safe-Phrase mapping over a 256-word phonetic dictionary.
 * - Constant-time phrase comparison via MessageDigest.isEqual.
 * - Anti-Replay randomized spoken Challenge-Response generator.
 */
@Component
public class SafeWordEngine {

    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // Curated 256-word phonetic dictionary (easy to speak & hear clearly over phone calls)
    private static final String[] PHONETIC_WORDS = {
            "Amber", "Falcon", "Lotus", "Cedar", "Marble", "Comet", "Harbor", "Velvet",
            "Banyan", "Quartz", "Saffron", "Pebble", "Beacon", "Orchid", "Summit", "Canyon",
            "Anchor", "Willow", "Cobalt", "Meadow", "Prism", "Maple", "Glacier", "Tangerine",
            "Copper", "Horizon", "Juniper", "Lantern", "Silver", "Cypress", "Coral", "Timber",
            "Acorn", "Breeze", "Clover", "Dolphin", "Emerald", "Fountain", "Granite", "Hazel",
            "Indigo", "Jasmine", "Kestrel", "Lagoon", "Monarch", "Nectar", "Opal", "Pillar",
            "Quiver", "Redwood", "Sequoia", "Thistle", "Umber", "Voyage", "Walnut", "Zenith",
            "Almond", "Blossom", "Cardinal", "Diamond", "Eclipse", "Feather", "Galleon", "Heather",
            "Island", "Journey", "Kingdom", "Larkspur", "Magnolia", "Nightjar", "Olive", "Panther",
            "Quarry", "Rainbow", "Sandstone", "Tempest", "Unicorn", "Valley", "Whisper", "Yarrow",
            "Apricot", "Bamboo", "Cascade", "Daffodil", "Evergreen", "Firefly", "Gondola", "Harmony",
            "Ivory", "Jubilee", "Keystone", "Lavender", "Meridian", "Nebula", "Obsidian", "Paladin",
            "Quicksilver", "Radiant", "Sapphire", "Telescope", "Upland", "Veranda", "Wildflower", "Zephyr",
            "Aurora", "Birch", "Cinnamon", "Driftwood", "Estuary", "Flamingo", "Garnet", "Hibiscus",
            "Iceberg", "Jackal", "Kangaroo", "Lighthouse", "Marmot", "Narwhal", "Ocelot", "Pelican",
            "Quail", "Raccoon", "Starlight", "Trident", "Urchin", "Vanguard", "Wombat", "Yellowtail",
            "Albatross", "Bluebird", "Chestnut", "Dragonfly", "Edelweiss", "Foxglove", "Goldfinch", "Hawthorn",
            "Iris", "Jonquil", "Kingfisher", "Lemon", "Marigold", "Nutmeg", "Oleander", "Primrose",
            "Quince", "Rosemary", "Snowdrop", "Tulip", "Verbena", "Wisteria", "Zinnia", "Astrolabe",
            "Compass", "Dynamo", "Equinox", "Fulcrum", "Gyro", "Helix", "Impulse", "Kinetic",
            "Magnet", "Neutron", "Orbit", "Pendulum", "Quantum", "Reactor", "Solstice", "Turbine",
            "Vector", "Wavelength", "Xenon", "Yonder", "Acrobat", "Ballad", "Canvas", "Dancer",
            "Encore", "Fresco", "Gallery", "Harp", "Interlude", "Jester", "Koto", "Lyric",
            "Mosaic", "Nocturne", "Opera", "Prelude", "Quartet", "Rhapsody", "Sonata", "Tempo",
            "Ukulele", "Violin", "Waltz", "Xylophone", "Bridge", "Citadel", "Domain", "Fortress",
            "Gateway", "Haven", "Keep", "Labyrinth", "Manor", "Outpost", "Pavilion", "Rampart",
            "Sanctuary", "Tower", "Vault", "Watchtower", "Atlas", "Calypso", "Delphic", "Elysian",
            "Falconry", "Griffin", "Hyperion", "Icarus", "Jupiter", "Kronos", "Lyra", "Mercury",
            "Neptune", "Orion", "Pegasus", "Quasar", "Rigel", "Sirius", "Titan", "Uranus",
            "Vega", "Wayfarer", "Zircon", "Alpine", "Brook", "Crest", "Delta", "Fjord",
            "Geyser", "Highland", "Inlet", "Mesa", "Oasis", "Plateau", "Rapids", "Savanna"
    };

    private static final String[] CHALLENGE_COLORS = {
            "Blue", "Green", "Gold", "Silver", "Coral", "Violet", "Amber", "Teal"
    };
    private static final String[] CHALLENGE_NOUNS = {
            "Mango", "River", "Tiger", "Rocket", "Banyan", "Falcon", "Lantern", "Comet"
    };

    private final SecretKey aesMasterKey;

    public SafeWordEngine(@Value("${voicevault.security.aes-master-key}") String rawMasterKey) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(rawMasterKey.getBytes(StandardCharsets.UTF_8));
            this.aesMasterKey = new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize AES-256 master key", e);
        }
    }

    public String generateEncryptedCircleSecret() {
        byte[] secret = new byte[32];
        SECURE_RANDOM.nextBytes(secret);
        return encryptSecret(secret);
    }

    public String encryptSecret(byte[] plainSecret) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesMasterKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plainSecret);

            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherText.length);
            buffer.put(iv);
            buffer.put(cipherText);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt circle secret", e);
        }
    }

    public byte[] decryptSecret(String encryptedBase64) {
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedBase64);
            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_BYTES];
            buffer.get(iv);
            byte[] cipherText = new byte[buffer.remaining()];
            buffer.get(cipherText);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesMasterKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return cipher.doFinal(cipherText);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decrypt circle secret", e);
        }
    }

    public long currentWindowIndex(int rotationSeconds) {
        return Instant.now().getEpochSecond() / Math.max(15, rotationSeconds);
    }

    public long secondsRemainingInWindow(int rotationSeconds) {
        int step = Math.max(15, rotationSeconds);
        long epoch = Instant.now().getEpochSecond();
        return step - (epoch % step);
    }

    public String computeSafePhrase(byte[] circleSecret, long windowIndex) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(circleSecret, "HmacSHA256"));
            byte[] counterBytes = ByteBuffer.allocate(8).putLong(windowIndex).array();
            byte[] hmac = mac.doFinal(counterBytes);

            int n = PHONETIC_WORDS.length;
            int idx1 = (hmac[0] & 0xFF) % n;
            int idx2 = (hmac[4] & 0xFF) % n;
            int idx3 = (hmac[8] & 0xFF) % n;

            // Guarantee 3 distinct words for maximum clarity over voice calls
            if (idx2 == idx1) idx2 = (idx2 + 17) % n;
            while (idx3 == idx1 || idx3 == idx2) idx3 = (idx3 + 43) % n;

            return PHONETIC_WORDS[idx1] + "-" + PHONETIC_WORDS[idx2] + "-" + PHONETIC_WORDS[idx3];
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute RFC 6238 HMAC safe phrase", e);
        }
    }

    /**
     * Constant-time verification against current, previous (-1), and next (+1) windows
     * to handle clock skew and live phone call lag.
     */
    public boolean verifySafePhraseConstantTime(byte[] circleSecret, int rotationSeconds, String candidatePhrase) {
        String normalizedCandidate = normalizePhrase(candidatePhrase);
        if (normalizedCandidate.isEmpty()) return false;

        long currentWindow = currentWindowIndex(rotationSeconds);
        boolean matched = false;
        for (long offset = -1; offset <= 1; offset++) {
            String expected = normalizePhrase(computeSafePhrase(circleSecret, currentWindow + offset));
            if (constantTimeEquals(normalizedCandidate, expected)) {
                matched = true;
            }
        }
        return matched;
    }

    /**
     * Generates a fresh anti-replay spoken challenge to defeat pre-recorded soundboard attacks.
     */
    public String generateAntiReplayChallenge() {
        String color = CHALLENGE_COLORS[SECURE_RANDOM.nextInt(CHALLENGE_COLORS.length)];
        String noun = CHALLENGE_NOUNS[SECURE_RANDOM.nextInt(CHALLENGE_NOUNS.length)];
        int number = 11 + SECURE_RANDOM.nextInt(89);
        return color + "-" + noun + "-" + number;
    }

    public String hashPhraseSha256(String phrase) {
        try {
            String normalized = normalizePhrase(phrase);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(normalized.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash duress phrase", e);
        }
    }

    public boolean verifyPhraseHashConstantTime(String candidatePhrase, String storedBase64Hash) {
        if (storedBase64Hash == null || storedBase64Hash.isBlank()) return false;
        String candidateHash = hashPhraseSha256(candidatePhrase);
        return constantTimeEquals(candidateHash, storedBase64Hash);
    }

    public String normalizePhrase(String phrase) {
        if (phrase == null) return "";
        return phrase.trim()
                .toLowerCase()
                .replaceAll("[\\s_]+", "-")
                .replaceAll("-+", "-");
    }

    public boolean constantTimeEquals(String a, String b) {
        byte[] aBytes = a.getBytes(StandardCharsets.UTF_8);
        byte[] bBytes = b.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(aBytes, bBytes);
    }
}
