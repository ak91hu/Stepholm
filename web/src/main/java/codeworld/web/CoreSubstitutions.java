package codeworld.web;

import org.teavm.extension.spi.substitution.SimpleSubstitutionPolicy;
import org.teavm.extension.spi.substitution.SubstitutionSink;

/**
 * TeaVM class substitutions for JDK classes the core uses but the TeaVM class library lacks:
 * {@code java.util.SplittableRandom} is compiled from {@code codeworld.web.emu.java.util.SplittableRandom}.
 */
public final class CoreSubstitutions extends SimpleSubstitutionPolicy {

    @Override
    public void contribute(SubstitutionSink sink) {
        sink.selectClasses(named("java.util.SplittableRandom")).packagePrefix("codeworld.web.emu");
    }
}
