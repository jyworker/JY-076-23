package com.iyzipay;

public final class CRC {

    private static final int CRC16_INIT = 0xFFFF;

    private CRC() {
    }

    public static int crc16(byte[] data) {
        if (data == null) {
            throw new NullPointerException("data must not be null");
        }
        if (data.length == 0) {
            throw new IllegalArgumentException("data must not be empty");
        }
        int crc = CRC16_INIT;
        for (byte b : data) {
            crc ^= (b & 0xFF);
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x0001) != 0) {
                    crc = (crc >> 1) ^ 0xA001;
                } else {
                    crc >>= 1;
                }
            }
        }
        return crc;
    }
}
