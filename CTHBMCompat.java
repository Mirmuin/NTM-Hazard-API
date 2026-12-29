package cthbmcompat;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * NTM Hazard API 1.0.
 *
 * This addon intentionally links to HBM's hazard API through reflection. That
 * keeps the addon compile-time independent from HBM implementation classes,
 * while the Forge dependency declaration still makes HBM a required runtime
 * mod and guarantees its initialization order.
 */
@Mod(
    modid = "ntm_hazard_api",
    name = "NTM Hazard API",
    version = "1.0",
    dependencies = "required-after:hbm"
)
public class CTHBMCompat {

    private static final String LOG = "[NTM Hazard API]";
    private static final String HAZARD_REGISTRY_CLASS = "com.hbm.hazard.HazardRegistry";
    private static final String HAZARD_DATA_CLASS = "com.hbm.hazard.HazardData";
    private static final String HAZARD_BASE_CLASS = "com.hbm.hazard.type.HazardTypeBase";
    private static final String HAZARD_SYSTEM_CLASS = "com.hbm.hazard.HazardSystem";
    private static final String CONFIG_NAME = "NTMHazard.json";

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        File configFile = new File("config", CONFIG_NAME);

        if (!configFile.exists()) {
            try {
                writeExample(configFile);
                log("Created " + configFile.getPath()
                    + ". Edit the file and restart Minecraft.");
            } catch (Exception exception) {
                logError("Cannot create config file: " + exception);
                exception.printStackTrace();
                return;
            }
        }

        try {
            applyConfig(configFile);
        } catch (Throwable throwable) {
            logError("Loading failed: " + throwable);
            throwable.printStackTrace();
        }
    }

    private static void writeExample(File file) throws Exception {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
            throw new IllegalStateException("Cannot create config directory: " + parent);
        }

        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
            new FileOutputStream(file), "UTF-8"));
        try {
            writer.write("{\n");
            writer.write("  \"data\": [\n");
            writer.write("    {\n");
            writer.write("      \"item\": \"minecraft:iron_ingot\",\n");
            writer.write("      \"hazards\": {\n");
            writer.write("        \"RADIATION\": 1.0\n");
            writer.write("      }\n");
            writer.write("    },\n");
            writer.write("    {\n");
            writer.write("      \"item\": \"customthings:item\",\n");
            writer.write("      \"metadata\": 2,\n");
            writer.write("      \"hazards\": {\n");
            writer.write("        \"RADIATION\": 60.0,\n");
            writer.write("        \"HOT\": 9.0,\n");
            writer.write("        \"HYDROACTIVE\": 9.0\n");
            writer.write("      }\n");
            writer.write("    }\n");
            writer.write("  ]\n");
            writer.write("}\n");
        } finally {
            writer.close();
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyConfig(File configFile) throws Exception {
        ClassLoader loader = CTHBMCompat.class.getClassLoader();

        // Resolve HBM classes by name to avoid compile-time HBM dependencies.
        Class<?> hazardRegistryClass = Class.forName(HAZARD_REGISTRY_CLASS, true, loader);
        Class<?> hazardDataClass = Class.forName(HAZARD_DATA_CLASS, true, loader);
        Class<?> hazardBaseClass = Class.forName(HAZARD_BASE_CLASS, true, loader);
        Class<?> hazardSystemClass = Class.forName(HAZARD_SYSTEM_CLASS, true, loader);

        Method addEntry = hazardDataClass.getMethod(
            "addEntry", hazardBaseClass, Float.TYPE, Boolean.TYPE);
        Method register = hazardSystemClass.getMethod(
            "register", Object.class, hazardDataClass);
        Method setMutex = hazardDataClass.getMethod("setMutex", Integer.TYPE);

        Object root = new MiniJsonParser(readFile(configFile)).parse();
        if (!(root instanceof Map)) {
            throw new IllegalArgumentException("Root JSON value must be an object.");
        }

        Object dataValue = ((Map<String, Object>) root).get("data");
        if (!(dataValue instanceof List)) {
            throw new IllegalArgumentException("Missing top-level 'data' array.");
        }

        List<Object> entries = (List<Object>) dataValue;
        int registeredRules = 0;
        int skippedRules = 0;
        int registeredHazards = 0;

        for (int index = 0; index < entries.size(); index++) {
            Object entryValue = entries.get(index);
            String prefix = "data[" + index + "]: ";

            if (!(entryValue instanceof Map)) {
                logError(prefix + "entry is not an object; skipped.");
                skippedRules++;
                continue;
            }

            Map<String, Object> entry = (Map<String, Object>) entryValue;
            Object hazardsValue = entry.get("hazards");
            if (!(hazardsValue instanceof Map) || ((Map<?, ?>) hazardsValue).isEmpty()) {
                logError(prefix + "missing or empty 'hazards' object; skipped.");
                skippedRules++;
                continue;
            }

            Object itemValue = entry.get("item");
            Object oreDictValue = entry.get("oreDict");
            boolean hasItem = itemValue instanceof String
                && !((String) itemValue).trim().isEmpty();
            boolean hasOreDict = oreDictValue instanceof String
                && !((String) oreDictValue).trim().isEmpty();

            if (hasItem == hasOreDict) {
                logError(prefix + "specify exactly one of 'item' (full modid:item_id) or 'oreDict'.");
                skippedRules++;
                continue;
            }

            boolean override = Boolean.TRUE.equals(entry.get("override"));
            Object target;
            String targetDescription;

            if (hasItem) {
                String itemId = ((String) itemValue).trim();
                int metadata = readMetadata(entry.get("metadata"), prefix);
                target = resolveItemStack(itemId, metadata, loader);
                if (target == null) {
                    logError(prefix + "item '" + itemId
                        + "' was not found in the item registry; skipped.");
                    skippedRules++;
                    continue;
                }
                targetDescription = itemId + " (metadata " + metadata + ")";
            } else {
                targetDescription = ((String) oreDictValue).trim();
                target = targetDescription;
            }

            Object hazardData = hazardDataClass.newInstance();
            Object mutexValue = entry.get("mutex");
            if (mutexValue instanceof Number) {
                setMutex.invoke(hazardData,
                    Integer.valueOf(((Number) mutexValue).intValue()));
            }

            Map<String, Object> hazards = (Map<String, Object>) hazardsValue;
            int validHazardsForTarget = 0;

            for (Map.Entry<String, Object> hazardEntry : hazards.entrySet()) {
                if (!(hazardEntry.getKey() instanceof String)) {
                    logError(prefix + "hazard names must be strings; one value skipped.");
                    continue;
                }

                String hazardName = hazardEntry.getKey().trim().toUpperCase(Locale.ENGLISH);
                Object levelValue = hazardEntry.getValue();
                if (!(levelValue instanceof Number)) {
                    logError(prefix + "level for '" + hazardName + "' must be a number; skipped.");
                    continue;
                }

                float level = ((Number) levelValue).floatValue();
                if (Float.isNaN(level) || Float.isInfinite(level) || level < 0.0F) {
                    logError(prefix + "level for '" + hazardName
                        + "' must be finite and >= 0; skipped.");
                    continue;
                }

                Object hazardType;
                try {
                    Field field = hazardRegistryClass.getField(hazardName);
                    hazardType = field.get(null);
                } catch (NoSuchFieldException exception) {
                    logError(prefix + "unknown HBM hazard '" + hazardName + "'; skipped.");
                    continue;
                }

                if (hazardType == null || !hazardBaseClass.isInstance(hazardType)) {
                    logError(prefix + "HBM hazard '" + hazardName
                        + "' is not initialized; skipped.");
                    continue;
                }

                addEntry.invoke(hazardData, hazardType, Float.valueOf(level),
                    Boolean.valueOf(override));
                validHazardsForTarget++;
            }

            if (validHazardsForTarget > 0) {
                register.invoke(null, target, hazardData);
                registeredRules++;
                registeredHazards += validHazardsForTarget;
                log("Registered " + validHazardsForTarget + " hazard(s) for "
                    + targetDescription + (override ? " [override]" : ""));
            } else {
                logError(prefix + "no valid hazards; target was not registered.");
                skippedRules++;
            }
        }

        log("Finished: " + registeredRules + " rule(s), " + registeredHazards
            + " hazard(s), " + skippedRules + " skipped rule(s).");
    }

    private static int readMetadata(Object value, String prefix) {
        if (value == null) {
            return 0;
        }
        if (!(value instanceof Number)) {
            logError(prefix + "'metadata' must be a non-negative integer; using 0.");
            return 0;
        }

        double metadata = ((Number) value).doubleValue();
        if (Double.isNaN(metadata) || Double.isInfinite(metadata)
            || metadata < 0.0D || metadata > Integer.MAX_VALUE
            || metadata != Math.floor(metadata)) {
            logError(prefix + "'metadata' must be a non-negative integer; using 0.");
            return 0;
        }
        return (int) metadata;
    }

    private static Object resolveItemStack(String itemId, int metadata,
                                           ClassLoader loader) throws Exception {
        int separator = itemId.indexOf(':');
        if (separator <= 0 || separator != itemId.lastIndexOf(':')
            || separator == itemId.length() - 1) {
            logError("Invalid item ID '" + itemId
                + "'. Use namespace:item_name, for example minecraft:iron_ingot.");
            return null;
        }

        String modId = itemId.substring(0, separator).trim();
        String registryName = itemId.substring(separator + 1).trim();
        if (modId.isEmpty() || registryName.isEmpty()) {
            return null;
        }

        Class<?> gameRegistry = Class.forName(
            "cpw.mods.fml.common.registry.GameRegistry", true, loader);
        Object item = invokeRegistryLookup(gameRegistry, "findItem", modId, registryName);

        if (item == null) {
            Object block = invokeRegistryLookup(gameRegistry, "findBlock", modId, registryName);
            if (block != null) {
                Class<?> itemClass = Class.forName("net.minecraft.item.Item", true, loader);
                Class<?> blockClass = Class.forName("net.minecraft.block.Block", true, loader);
                Method getItemFromBlock = itemClass.getMethod("getItemFromBlock", blockClass);
                item = getItemFromBlock.invoke(null, block);
            }
        }

        if (item == null) {
            return null;
        }

        Class<?> itemClass = Class.forName("net.minecraft.item.Item", true, loader);
        Class<?> itemStackClass = Class.forName("net.minecraft.item.ItemStack", true, loader);
        Constructor<?> constructor = itemStackClass.getConstructor(
            itemClass, Integer.TYPE, Integer.TYPE);
        return constructor.newInstance(item, Integer.valueOf(1), Integer.valueOf(metadata));
    }

    private static Object invokeRegistryLookup(Class<?> registryClass, String methodName,
                                               String modId, String registryName) {
        try {
            Method method = registryClass.getMethod(
                methodName, String.class, String.class);
            return method.invoke(null, modId, registryName);
        } catch (NoSuchMethodException exception) {
            return null;
        } catch (Exception exception) {
            logError("Registry lookup failed for " + modId + ":" + registryName
                + " (" + methodName + "): " + exception);
            return null;
        }
    }

    private static String readFile(File file) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            new FileInputStream(file), "UTF-8"));
        try {
            StringBuilder result = new StringBuilder();
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                result.append(buffer, 0, count);
            }
            return result.toString();
        } finally {
            reader.close();
        }
    }

    private static void log(String message) {
        System.out.println(LOG + " " + message);
    }

    private static void logError(String message) {
        System.err.println(LOG + " WARNING: " + message);
    }

    /** Minimal JSON parser used to avoid an additional runtime library. */
    static final class MiniJsonParser {
        private final String text;
        private int pos;

        MiniJsonParser(String text) {
            this.text = text == null ? "" : text;
            this.pos = 0;
        }

        Object parse() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (pos != text.length()) {
                fail("Trailing characters");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (pos >= text.length()) {
                fail("Unexpected end of input");
            }

            char current = text.charAt(pos);
            if (current == '{') return parseObject();
            if (current == '[') return parseArray();
            if (current == '"') return parseString();
            if (current == 't') {
                expectWord("true");
                return Boolean.TRUE;
            }
            if (current == 'f') {
                expectWord("false");
                return Boolean.FALSE;
            }
            if (current == 'n') {
                expectWord("null");
                return null;
            }
            if (current == '-' || isDigit(current)) return parseNumber();

            fail("Unexpected character '" + current + "'");
            return null;
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> object = new LinkedHashMap<String, Object>();
            expect('{');
            skipWhitespace();
            if (take('}')) return object;

            while (true) {
                skipWhitespace();
                if (pos >= text.length() || text.charAt(pos) != '"') {
                    fail("Expected object key");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                object.put(key, parseValue());
                skipWhitespace();
                if (take('}')) return object;
                expect(',');
            }
        }

        private List<Object> parseArray() {
            List<Object> array = new ArrayList<Object>();
            expect('[');
            skipWhitespace();
            if (take(']')) return array;

            while (true) {
                array.add(parseValue());
                skipWhitespace();
                if (take(']')) return array;
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (pos < text.length()) {
                char current = text.charAt(pos++);
                if (current == '"') return result.toString();
                if (current != '\\') {
                    if (current < 0x20) fail("Control character in string");
                    result.append(current);
                    continue;
                }

                if (pos >= text.length()) fail("Unterminated escape");
                char escaped = text.charAt(pos++);
                switch (escaped) {
                    case '"': result.append('"'); break;
                    case '\\': result.append('\\'); break;
                    case '/': result.append('/'); break;
                    case 'b': result.append('\b'); break;
                    case 'f': result.append('\f'); break;
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;
                    case 'u':
                        if (pos + 4 > text.length()) fail("Invalid unicode escape");
                        try {
                            result.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException exception) {
                            fail("Invalid unicode escape");
                        }
                        pos += 4;
                        break;
                    default:
                        fail("Invalid escape character: " + escaped);
                }
            }
            fail("Unterminated string");
            return null;
        }

        private Number parseNumber() {
            int start = pos;
            take('-');

            if (!take('0')) {
                if (pos >= text.length() || !isDigit(text.charAt(pos))) {
                    fail("Invalid number");
                }
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            }

            if (take('.')) {
                if (pos >= text.length() || !isDigit(text.charAt(pos))) {
                    fail("Invalid fraction");
                }
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            }

            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                if (pos >= text.length() || !isDigit(text.charAt(pos))) {
                    fail("Invalid exponent");
                }
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            }

            String number = text.substring(start, pos);
            try {
                return Double.valueOf(number);
            } catch (NumberFormatException exception) {
                fail("Invalid number: " + number);
                return null;
            }
        }

        private boolean isDigit(char character) {
            return character >= '0' && character <= '9';
        }

        private void expectWord(String word) {
            if (!text.regionMatches(pos, word, 0, word.length())) {
                fail("Expected '" + word + "'");
            }
            pos += word.length();
        }

        private void expect(char expected) {
            if (pos >= text.length() || text.charAt(pos) != expected) {
                fail("Expected '" + expected + "'");
            }
            pos++;
        }

        private boolean take(char expected) {
            if (pos < text.length() && text.charAt(pos) == expected) {
                pos++;
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (pos < text.length()) {
                char current = text.charAt(pos);
                if (current == ' ' || current == '\n' || current == '\r'
                    || current == '\t' || current == '\uFEFF') {
                    pos++;
                } else {
                    return;
                }
            }
        }

        private void fail(String message) {
            throw new IllegalArgumentException(message + " at character " + pos);
        }
    }
}
