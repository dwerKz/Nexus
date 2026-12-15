package ro.tuc.ds2026.balancing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ConsistentHashRingTest {

    private static List<String> keys(int count) {
        Random random = new Random(42);
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            keys.add(new UUID(random.nextLong(), random.nextLong()).toString());
        }
        return keys;
    }

    private static int[] distribution(ConsistentHashRing ring, List<String> keys) {
        int[] counts = new int[ring.replicas() + 1];
        for (String key : keys) {
            counts[ring.select(key)]++;
        }
        return counts;
    }

    @Test
    void sameKeyAlwaysGoesToTheSameReplica() {
        ConsistentHashRing ring = new ConsistentHashRing(3, 160, ConsistentHashRing.uniformWeights(3));
        String key = UUID.randomUUID().toString();
        int first = ring.select(key);
        for (int i = 0; i < 100; i++) {
            assertEquals(first, ring.select(key));
        }
    }

    @Test
    void singleReplicaReceivesEverything() {
        ConsistentHashRing ring = new ConsistentHashRing(1, 10, ConsistentHashRing.uniformWeights(1));
        for (String key : keys(200)) {
            assertEquals(1, ring.select(key));
        }
    }

    @Test
    void keysAreSpreadAcrossReplicas() {
        List<String> keys = keys(3000);
        ConsistentHashRing ring = new ConsistentHashRing(3, 160, ConsistentHashRing.uniformWeights(3));

        int[] counts = distribution(ring, keys);

        for (int replica = 1; replica <= 3; replica++) {
            assertTrue(counts[replica] > 600 && counts[replica] < 1400, "replica " + replica + " got " + counts[replica]);
        }
    }

    @Test
    void addingAReplicaOnlyMovesKeysToTheNewReplica() {
        List<String> keys = keys(3000);
        ConsistentHashRing before = new ConsistentHashRing(3, 160, ConsistentHashRing.uniformWeights(3));
        ConsistentHashRing after = new ConsistentHashRing(4, 160, ConsistentHashRing.uniformWeights(4));

        int moved = 0;
        for (String key : keys) {
            int oldReplica = before.select(key);
            int newReplica = after.select(key);
            if (oldReplica != newReplica) {
                moved++;
                assertEquals(4, newReplica);
            }
        }

        assertTrue(moved > 0 && moved < keys.size() * 0.4, "moved " + moved);
    }

    @Test
    void weightsSkewTheDistribution() {
        List<String> keys = keys(4000);
        ConsistentHashRing ring = new ConsistentHashRing(3, 160, new double[] {1, 1, 2});

        int[] counts = distribution(ring, keys);

        assertTrue(counts[3] > 1600 && counts[3] < 2400, "replica 3 got " + counts[3]);
    }

    @Test
    void invalidConfigurationIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(0, 10, new double[0]));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(2, 0, new double[] {1, 1}));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(2, 10, new double[] {1}));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(2, 10, new double[] {1, 0}));
    }

    @Test
    void weightsAreParsedFromText() {
        assertEquals(3, ConsistentHashRing.parseWeights("", 3).length);
        assertEquals(2.0, ConsistentHashRing.parseWeights("1, 2", 2)[1]);
        assertThrows(IllegalArgumentException.class, () -> ConsistentHashRing.parseWeights("1,2", 3));
        assertThrows(IllegalArgumentException.class, () -> ConsistentHashRing.parseWeights("a,b", 2));
    }
}
