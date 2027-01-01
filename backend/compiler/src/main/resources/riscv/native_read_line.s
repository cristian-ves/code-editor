# Reads a line, without its end, as a new string and returns its address in a0.
.text
native_read_line:
    mv t5, ra
    addi t3, s1, 4
native_read_line_1:
    jal native_read_byte
    bltz a0, native_read_line_3
    li t4, 10
    beq a0, t4, native_read_line_3
    li t4, 13
    beq a0, t4, native_read_line_1
    bltu t3, s2, native_read_line_2
    j native_error_heap
native_read_line_2:
    sb a0, 0(t3)
    addi t3, t3, 1
    j native_read_line_1
native_read_line_3:
    sub t4, t3, s1
    addi t4, t4, -4
    addi a0, t4, 11
    srli a0, a0, 3
    jal native_alloc
    sw t4, 0(a0)
    jr t5
