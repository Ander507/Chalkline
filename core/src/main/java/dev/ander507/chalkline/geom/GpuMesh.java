package dev.ander507.chalkline.geom;

/** A mesh living in a GPU buffer, created by the adapter. */
public interface GpuMesh extends AutoCloseable {
    @Override
    void close();
}
