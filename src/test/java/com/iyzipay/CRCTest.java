package com.iyzipay;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CRCTest {

    @Test(expected = NullPointerException.class)
    public void should_throw_null_pointer_exception_given_null_data() {
        CRC.crc16(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_throw_illegal_argument_exception_given_empty_data() {
        CRC.crc16(new byte[0]);
    }

    @Test
    public void should_calculate_crc16_given_valid_data() {
        byte[] data = "123456789".getBytes();
        int crc = CRC.crc16(data);
        assertEquals(0x4B37, crc);
    }

    @Test
    public void should_calculate_crc16_given_single_byte() {
        byte[] data = new byte[]{0x00};
        int crc = CRC.crc16(data);
        assertEquals(0x40BF, crc);
    }
}
