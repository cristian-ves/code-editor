# Reads an integer of 32 bits and returns it in a0.
.data
.align 3
largest_int: .double 2147483647.0
smallest_int: .double -2147483648.0
.text
native_read_int:
    mv a6, ra
    li a0, 0
    jal native_read_number
    la t0, largest_int
    fld ft0, 0(t0)
    fle.d t1, fa0, ft0
    beqz t1, native_read_int_1
    fld ft0, 8(t0)
    fle.d t1, ft0, fa0
    beqz t1, native_read_int_1
    fcvt.w.d a0, fa0, rtz
    jr a6
native_read_int_1:
    j native_error_input
