package com.iyzipay;

public final class Crc16Validate {

    private Crc16Validate() {
    }

    public static boolean validate(byte[] data, int expectedCrc) {
        if (data == null) {
            throw new NullPointerException("data must not be null");
        }
        if (data.length == 0) {
            throw new IllegalArgumentException("data must not be empty");
        }
        int calculatedCrc = CRC.crc16(data);
        return calculatedCrc == expectedCrc;
    }

    public static int calculate(byte[] data) {
        if (data == null) {
            throw new NullPointerException("data must not be null");
        }
        if (data.length == 0) {
            throw new IllegalArgumentException("data must not be empty");
        }
        return CRC.crc16(data);
    }
}
