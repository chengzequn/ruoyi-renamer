package cn.chengzequn;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TextFileIO {

    public static final class TextData {
        public final String content;
        public final Charset charset;
        public final boolean bom;

        public TextData(String content, Charset charset, boolean bom) {
            this.content = content;
            this.charset = charset;
            this.bom = bom;
        }
    }

    private static final Charset FALLBACK_CHARSET = initFallbackCharset();

    private TextFileIO() {
    }

    public static TextData readText(Path path) throws IOException {
        return parse(Files.readAllBytes(path));
    }

    public static TextData readText(InputStream in) throws IOException {
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int len;
            while ((len = stream.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            return parse(out.toByteArray());
        }
    }

    private static TextData parse(byte[] bytes) throws IOException {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            return new TextData(decode(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8), StandardCharsets.UTF_8, true);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE) {
            return new TextData(decode(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16LE), StandardCharsets.UTF_16LE, true);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
            return new TextData(decode(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE), StandardCharsets.UTF_16BE, true);
        }
        try {
            return new TextData(decode(bytes, 0, bytes.length, StandardCharsets.UTF_8), StandardCharsets.UTF_8, false);
        } catch (CharacterCodingException e) {
            try {
                return new TextData(decode(bytes, 0, bytes.length, FALLBACK_CHARSET), FALLBACK_CHARSET, false);
            } catch (CharacterCodingException ignored) {
                return null;
            }
        }
    }

    public static void writeText(Path path, TextData data, String content) throws IOException {
        ByteBuffer encoded = data.charset.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(content));
        byte[] body = new byte[encoded.remaining()];
        encoded.get(body);

        byte[] bom = bomBytes(data.charset, data.bom);
        byte[] output = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, output, 0, bom.length);
        System.arraycopy(body, 0, output, bom.length, body.length);
        Files.write(path, output);
    }

    private static Charset initFallbackCharset() {
        try {
            return Charset.forName("GB18030");
        } catch (Exception e) {
            return StandardCharsets.ISO_8859_1;
        }
    }

    private static String decode(byte[] bytes, int offset, int length, Charset charset) throws CharacterCodingException {
        return charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, offset, length))
                .toString();
    }

    private static byte[] bomBytes(Charset charset, boolean bom) {
        if (!bom) {
            return new byte[0];
        }
        if (charset.equals(StandardCharsets.UTF_8)) {
            return new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        }
        if (charset.equals(StandardCharsets.UTF_16LE)) {
            return new byte[]{(byte) 0xFF, (byte) 0xFE};
        }
        if (charset.equals(StandardCharsets.UTF_16BE)) {
            return new byte[]{(byte) 0xFE, (byte) 0xFF};
        }
        return new byte[0];
    }
}
