package dev.ander507.chalkline.mc;

import java.nio.file.Path;

/** The few facts only the loader knows. */
public record LoaderInfo(String loaderName, Path configDir, String modVersion) { }
