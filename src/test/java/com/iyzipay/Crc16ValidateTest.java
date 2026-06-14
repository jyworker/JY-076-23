package com.iyzipay;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class Crc16ValidateTest {

    @Test(expected = NullPointerException.class)
    public void should_throw_null_pointer_exception_given_null_data_in_validate() {
        Crc16Validate.validate(null, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_throw_illegal_argument_exception_given_empty_data_in_validate() {
        Crc16Validate.validate(new byte[0], 0);
    }

    @Test(expected = NullPointerException.class)
    public void should_throw_null_pointer_exception_given_null_data_in_calculate() {
        Crc16Validate.calculate(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_throw_illegal_argument_exception_given_empty_data_in_calculate() {
        Crc16Validate.calculate(new byte[0]);
    }

    @Test
    public void should_return_true_when_validate_crc_matches() {
        byte[] data = "123456789".getBytes();
        int expectedCrc = 0x4B37;
        assertTrue(Crc16Validate.validate(data, expectedCrc));
    }

    @Test
    public void should_return_false_when_validate_crc_mismatches() {
        byte[] data = "123456789".getBytes();
        int wrongCrc = 0xFFFF;
        assertFalse(Crc16Validate.validate(data, wrongCrc));
    }

    @Test
    public void should_calculate_crc16_given_valid_data() {
        byte[] data = "123456789".getBytes();
        int crc = Crc16Validate.calculate(data);
        assertEquals(0x4B37, crc);
    }
}
