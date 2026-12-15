package ro.tuc.ds2026.balancing;

public interface ReplicaSelector {

    int select(String key);

    int replicas();
}
