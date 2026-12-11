package codeworld.algo.trace;

/** Per-step operation costs (spec 3.9), shared by the step records. */
final class Costs {

    static final Metrics NONE = new Metrics(0, 0, 0, 0);
    static final Metrics COMPARE = new Metrics(1, 0, 0, 0);
    static final Metrics READ = new Metrics(0, 1, 0, 0);
    static final Metrics WRITE = new Metrics(0, 0, 1, 0);
    static final Metrics READ_WRITE = new Metrics(0, 1, 1, 0);
    static final Metrics SWAP = new Metrics(0, 0, 2, 1);

    private Costs() {
    }
}
