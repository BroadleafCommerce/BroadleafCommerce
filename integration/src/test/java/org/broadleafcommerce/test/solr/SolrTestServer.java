/*-
 * #%L
 * BroadleafCommerce Integration
 * %%
 * Copyright (C) 2009 - 2026 Broadleaf Commerce
 * %%
 * Licensed under the Broadleaf Fair Use License Agreement, Version 1.0
 * (the "Fair Use License" located  at http://license.broadleafcommerce.org/fair_use_license-1.0.txt)
 * unless the restrictions on use therein are violated and require payment to Broadleaf in which case
 * the Broadleaf End User License Agreement (EULA), Version 1.1
 * (the "Commercial License" located at http://license.broadleafcommerce.org/commercial_license-1.1.txt)
 * shall apply.
 *
 * Alternatively, the Commercial License may be replaced with a mutually agreed upon license (the "Custom License")
 * between you and Broadleaf Commerce. You may not use this file except in compliance with the applicable license.
 * #L%
 */
package org.broadleafcommerce.test.solr;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Starts a real Solr server for the Solr integration tests, in standalone (user-managed) or SolrCloud mode.
 * <p>
 * Solr 7 and 8 are supported too: they use the full distribution and the short {@code bin/solr} options.
 * <p>
 * Each {@code solr.test.*} setting is read from a system property, then from {@code solr-test.properties} on the
 * test classpath, then falls back to its default.
 * <p>
 * The Solr distribution is taken from {@code solr.test.dist} when set, otherwise the slim distribution of
 * {@code solr.test.version} is downloaded once into {@code solr.test.cacheDir}. The JVM running Solr is taken from
 * {@code solr.test.javaHome}, defaulting to the JVM running the tests. The catalog configset can be replaced with
 * {@code solr.test.configDir}. The server is stopped when the JVM exits.
 */
public class SolrTestServer {

    private static final Log LOG = LogFactory.getLog(SolrTestServer.class);

    public static final String CATALOG_CONFIG_NAME = "blc/catalog/conf";
    public static final String PRIMARY_CORE = "catalogs";
    public static final String REINDEX_CORE = "catalogs_reindex";

    protected static final Properties SETTINGS = loadSettings();

    protected static final String VERSION = setting("solr.test.version", "9.11.0");
    protected static final boolean BEFORE_SOLR_9 = Integer.parseInt(VERSION.substring(0, VERSION.indexOf('.'))) < 9;
    protected static final String DIST_NAME = BEFORE_SOLR_9 ? "solr-" + VERSION : "solr-" + VERSION + "-slim";
    protected static final String DOWNLOAD_URL = setting("solr.test.downloadUrl", BEFORE_SOLR_9
            ? "https://archive.apache.org/dist/lucene/solr/%1$s/solr-%1$s.tgz"
            : "https://archive.apache.org/dist/solr/solr/%1$s/solr-%1$s-slim.tgz");
    protected static final Path CACHE_DIR = Path.of(setting("solr.test.cacheDir",
            Path.of(System.getProperty("java.io.tmpdir"), "broadleaf-solr-test").toString()));
    protected static final String JAVA_HOME = setting("solr.test.javaHome", System.getProperty("java.home"));
    protected static final long START_TIMEOUT_SECONDS = 180;
    protected static final Pattern INSTANCE_DIR = Pattern.compile("\"instanceDir\"\\s*:\\s*\"([^\"]+)\"");

    private static SolrTestServer standalone;
    private static SolrTestServer cloud;

    protected final boolean cloudMode;
    protected final Path distribution;
    protected final Path solrHome;
    protected final int port;

    protected SolrTestServer(boolean cloudMode) throws IOException, InterruptedException {
        this.cloudMode = cloudMode;
        this.distribution = resolveDistribution();
        this.solrHome = Files.createTempDirectory("blc-solr-" + (cloudMode ? "cloud" : "standalone"));
        this.port = findFreePort();
        start();
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop));
    }

    public static synchronized SolrTestServer standalone() throws IOException, InterruptedException {
        if (standalone == null) {
            standalone = new SolrTestServer(false);
        }
        return standalone;
    }

    public static synchronized SolrTestServer cloud() throws IOException, InterruptedException {
        if (cloud == null) {
            cloud = new SolrTestServer(true);
        }
        return cloud;
    }

    public String getBaseUrl() {
        return "http://localhost:" + port + "/solr";
    }

    public String getZkHost() {
        return "localhost:" + (port + 1000);
    }

    public String getVersion() {
        return VERSION;
    }

    /**
     * Reads the instance directory behind a core name over plain HTTP, independent of the SolrJ version under test.
     */
    public String coreInstanceDir(String core) throws IOException {
        URI uri = URI.create(getBaseUrl() + "/admin/cores?action=STATUS&indexInfo=false&wt=json&core=" + core);
        try (InputStream in = uri.toURL().openStream()) {
            Matcher matcher = INSTANCE_DIR.matcher(new String(in.readAllBytes()));
            return matcher.find() ? matcher.group(1) : null;
        }
    }

    protected void start() throws IOException, InterruptedException {
        Files.copy(distribution.resolve("server/solr/solr.xml"), solrHome.resolve("solr.xml"));
        Path zooConfig = distribution.resolve("server/solr/zoo.cfg");
        if (cloudMode && Files.exists(zooConfig)) {
            Files.copy(zooConfig, solrHome.resolve("zoo.cfg"));
        }
        List<String> args = new ArrayList<>(List.of("start", "-p", String.valueOf(port), BEFORE_SOLR_9 ? "-s" : "--solr-home",
                solrHome.toString()));
        if (cloudMode) {
            args.add("-c");
        } else {
            createCore(PRIMARY_CORE);
            createCore(REINDEX_CORE);
            if (!BEFORE_SOLR_9) {
                args.add("--user-managed");
            }
        }
        LOG.info("Starting Solr " + VERSION + (cloudMode ? " (SolrCloud, embedded ZooKeeper on " + getZkHost() + ")"
                : " (standalone, cores " + PRIMARY_CORE + " and " + REINDEX_CORE + ")") + " on port " + port
                + " with Java " + JAVA_HOME + ", Solr home " + solrHome);
        long start = System.currentTimeMillis();
        run(args);
        waitUntilUp();
        LOG.info("Solr started in " + seconds(start) + " at " + getBaseUrl());
        if (cloudMode) {
            LOG.info("Uploading the catalog configset to ZooKeeper as " + CATALOG_CONFIG_NAME);
            run(List.of("zk", "upconfig", BEFORE_SOLR_9 ? "-n" : "--conf-name", CATALOG_CONFIG_NAME,
                    BEFORE_SOLR_9 ? "-d" : "--conf-dir", catalogConfDir().toString(), BEFORE_SOLR_9 ? "-z" : "--zk-host", getZkHost()));
        }
    }

    public void stop() {
        try {
            LOG.info("Stopping Solr on port " + port);
            run(List.of("stop", "-p", String.valueOf(port)));
        } catch (Exception e) {
            LOG.warn("Unable to stop Solr on port " + port, e);
        }
    }

    protected void createCore(String name) throws IOException {
        Path core = solrHome.resolve(name);
        copyDirectory(catalogConfDir(), core.resolve("conf"));
        Files.writeString(core.resolve("core.properties"), "name=" + name + "\n");
    }

    protected Path catalogConfDir() {
        String configDir = setting("solr.test.configDir", null);
        if (configDir != null) {
            return Path.of(configDir);
        }
        try {
            return Path.of(getClass().getResource("/solr/catalog/conf").toURI());
        } catch (Exception e) {
            throw new IllegalStateException("The catalog configset is missing from the test classpath", e);
        }
    }

    protected Path resolveDistribution() throws IOException, InterruptedException {
        String dist = setting("solr.test.dist", null);
        if (dist != null) {
            LOG.info("Using the Solr distribution from solr.test.dist: " + dist);
            return Path.of(dist);
        }
        Path extracted = CACHE_DIR.resolve(DIST_NAME);
        if (Files.exists(extracted.resolve("bin/solr"))) {
            LOG.info("Using the cached Solr " + VERSION + " distribution: " + extracted);
            return extracted;
        }
        Files.createDirectories(CACHE_DIR);
        Path archive = CACHE_DIR.resolve(DIST_NAME + ".tgz");
        if (Files.exists(archive)) {
            LOG.info("Using the cached Solr " + VERSION + " archive: " + archive);
        } else {
            download(String.format(DOWNLOAD_URL, VERSION), archive);
        }
        LOG.info("Extracting " + archive + " into " + CACHE_DIR);
        long start = System.currentTimeMillis();
        Process tar = new ProcessBuilder("tar", "-xzf", archive.toString(), "-C", CACHE_DIR.toString())
                .inheritIO().start();
        if (tar.waitFor() != 0) {
            throw new IllegalStateException("Unable to extract " + archive);
        }
        LOG.info("Extracted Solr " + VERSION + " in " + seconds(start) + ": " + extracted);
        return extracted;
    }

    /**
     * Downloads to a {@code .part} file first, so that an interrupted download is never mistaken for a complete one.
     */
    protected void download(String url, Path archive) throws IOException {
        Path partial = CACHE_DIR.resolve(archive.getFileName() + ".part");
        URLConnection connection = URI.create(url).toURL().openConnection();
        long total = connection.getContentLengthLong();
        LOG.info("Downloading Solr " + VERSION + " (" + (total > 0 ? megabytes(total) : "unknown size") + ") from " + url
                + " to " + archive + ". This happens once; set solr.test.dist to use an existing Solr instead.");
        long start = System.currentTimeMillis();
        long done = 0;
        int nextPercent = 10;
        long nextLogAt = start + TimeUnit.SECONDS.toMillis(15);
        try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(partial)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                done += read;
                long now = System.currentTimeMillis();
                boolean percentReached = total > 0 && done * 100 / total >= nextPercent;
                if (percentReached || (total <= 0 && now >= nextLogAt)) {
                    LOG.info("Downloaded " + megabytes(done) + (total > 0 ? " of " + megabytes(total)
                            + " (" + done * 100 / total + "%)" : "") + ", " + speed(done, now - start));
                    while (total > 0 && done * 100 / total >= nextPercent) {
                        nextPercent += 10;
                    }
                    nextLogAt = now + TimeUnit.SECONDS.toMillis(15);
                }
            }
        }
        Files.move(partial, archive, StandardCopyOption.REPLACE_EXISTING);
        LOG.info("Downloaded Solr " + VERSION + " (" + megabytes(done) + ") in " + seconds(start));
    }

    protected void run(List<String> args) throws IOException, InterruptedException {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        List<String> command = new ArrayList<>();
        command.add(distribution.resolve(windows ? "bin/solr.cmd" : "bin/solr").toString());
        command.addAll(args);
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().put("JAVA_HOME", JAVA_HOME);
        builder.environment().put("SOLR_LOGS_DIR", solrHome.resolve("logs").toString());
        if (BEFORE_SOLR_9) {
            builder.environment().putIfAbsent("SOLR_JAVA_STACK_SIZE", "-Xss1m");
        }
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes());
        if (!process.waitFor(START_TIMEOUT_SECONDS, TimeUnit.SECONDS) || process.exitValue() != 0) {
            throw new IllegalStateException("bin/solr " + String.join(" ", args) + " failed:\n" + output);
        }
    }

    protected void waitUntilUp() throws InterruptedException {
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(START_TIMEOUT_SECONDS);
        while (System.currentTimeMillis() < deadline) {
            try {
                HttpURLConnection connection = (HttpURLConnection) URI.create(getBaseUrl() + "/admin/info/system")
                        .toURL().openConnection();
                if (connection.getResponseCode() == 200) {
                    return;
                }
            } catch (IOException e) {
                // not up yet
            }
            Thread.sleep(500);
        }
        throw new IllegalStateException("Solr did not start on port " + port);
    }

    /**
     * Reads {@code solr-test.properties} from the test classpath, if present.
     */
    protected static Properties loadSettings() {
        Properties properties = new Properties();
        try (InputStream in = SolrTestServer.class.getResourceAsStream("/solr-test.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read solr-test.properties", e);
        }
        return properties;
    }

    /**
     * Returns the system property if set, else the value from {@code solr-test.properties}, else the default.
     * Blank values count as unset.
     */
    protected static String setting(String name, String defaultValue) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = SETTINGS.getProperty(name);
        }
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    protected static String seconds(long start) {
        return String.format(Locale.ROOT, "%.1f s", (System.currentTimeMillis() - start) / 1000.0);
    }

    protected static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    protected static String speed(long bytes, long millis) {
        return String.format(Locale.ROOT, "%.1f MB/s", millis == 0 ? 0 : bytes / (1024.0 * 1024.0) / (millis / 1000.0));
    }

    /**
     * Picks a port below the operating system's ephemeral range, so that the embedded ZooKeeper port (Solr port + 1000)
     * stays valid and free as well.
     */
    protected static int findFreePort() {
        for (int i = 0; i < 100; i++) {
            int candidate = ThreadLocalRandom.current().nextInt(20000, 40000);
            if (isFree(candidate) && isFree(candidate + 1000)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No free port pair found for Solr and its embedded ZooKeeper");
    }

    protected static boolean isFree(int port) {
        try (ServerSocket ignored = new ServerSocket(port)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    protected static void copyDirectory(Path source, Path target) throws IOException {
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                Path destination = target.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
