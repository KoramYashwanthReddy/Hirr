package com.hyrrapp.modules.support.attachment.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

@Component
@Slf4j
public class ClamAvAttachmentScanner implements SupportAttachmentSecurityScanner {

    private final AttachmentSecurityProperties properties;

    public ClamAvAttachmentScanner(AttachmentSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getScannerName() {
        return "CLAMAV_NETWORK_DAEMON";
    }

    @Override
    public boolean isAvailable() {
        if (!properties.isEnabled()) {
            return false;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(properties.getClamavHost(), properties.getClamavPort()), 1000);
            try (OutputStream os = socket.getOutputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))) {
                os.write("zPING\0".getBytes(StandardCharsets.US_ASCII));
                os.flush();
                String response = reader.readLine();
                return response != null && response.trim().contains("PONG");
            }
        } catch (Exception e) {
            log.debug("ClamAV daemon not reachable at {}:{} ({})",
                    properties.getClamavHost(), properties.getClamavPort(), e.getMessage());
            return false;
        }
    }

    @Override
    public ScanResult scan(String attachmentId, String filename, String mediaType, byte[] content, String checksum) {
        long start = System.currentTimeMillis();
        if (content == null || content.length == 0) {
            return ScanResult.error(getScannerName(), "EMPTY_FILE_CONTENT", checksum, 0);
        }

        try (Socket socket = new Socket()) {
            socket.connect(
                    new InetSocketAddress(properties.getClamavHost(), properties.getClamavPort()),
                    properties.getClamavTimeoutMs()
            );
            socket.setSoTimeout(properties.getClamavTimeoutMs());

            try (OutputStream os = new BufferedOutputStream(socket.getOutputStream());
                 InputStream is = new BufferedInputStream(socket.getInputStream())) {

                // Send INSTREAM command
                os.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
                os.flush();

                // Stream chunks
                int chunkSize = 2048;
                for (int offset = 0; offset < content.length; offset += chunkSize) {
                    int len = Math.min(chunkSize, content.length - offset);
                    byte[] sizeBytes = ByteBuffer.allocate(4).putInt(len).array();
                    os.write(sizeBytes);
                    os.write(content, offset, len);
                }

                // Zero-length chunk to indicate end of stream
                os.write(new byte[]{0, 0, 0, 0});
                os.flush();

                // Read response
                BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.US_ASCII));
                String response = reader.readLine();
                long duration = System.currentTimeMillis() - start;

                if (response == null) {
                    return ScanResult.error(getScannerName(), "EMPTY_RESPONSE_FROM_SCANNER", checksum, duration);
                }

                String trimmed = response.trim();
                log.info("ClamAV response for attachment {}: {}", attachmentId, trimmed);

                if (trimmed.endsWith("OK")) {
                    return ScanResult.clean(getScannerName(), checksum, duration);
                } else if (trimmed.contains("FOUND")) {
                    String threat = trimmed.substring(trimmed.indexOf(':') + 1, trimmed.indexOf("FOUND")).trim();
                    return ScanResult.infected(getScannerName(), threat, checksum, duration);
                } else {
                    return ScanResult.suspicious(getScannerName(), trimmed, checksum, duration);
                }
            }
        } catch (SocketTimeoutException te) {
            long duration = System.currentTimeMillis() - start;
            log.warn("ClamAV scan timeout for attachment {}: {}", attachmentId, te.getMessage());
            return ScanResult.timeout(getScannerName(), checksum, duration);
        } catch (IOException e) {
            long duration = System.currentTimeMillis() - start;
            log.warn("ClamAV daemon connection error for attachment {}: {}", attachmentId, e.getMessage());
            return ScanResult.error(getScannerName(), "CONNECTION_FAILED: " + e.getMessage(), checksum, duration);
        }
    }
}

