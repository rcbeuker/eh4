package org.arcus.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

/**
 * Utility class for generating QR codes
 */
@ApplicationScoped
public class QrCodeGenerator
{
    private static final String IMAGE_FORMAT_PNG = "PNG";

    /**
     * Generate a QR code as a base64-encoded PNG image
     *
     * @param pText   The text to encode in the QR code
     * @param pWidth  Width of the QR code in pixels
     * @param pHeight Height of the QR code in pixels
     * @return Base64-encoded PNG image
     * @throws WriterException If QR code generation fails
     * @throws IOException     If image encoding fails
     */
    public String generateQrCodeBase64(String pText, int pWidth, int pHeight)
            throws WriterException, IOException
    {
        BitMatrix lMatrix = new MultiFormatWriter().encode(pText, BarcodeFormat.QR_CODE, pWidth, pHeight);
        ByteArrayOutputStream lBaos = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(lMatrix, IMAGE_FORMAT_PNG, lBaos);
        return Base64.getEncoder().encodeToString(lBaos.toByteArray());
    }
}
