# Writes the integer in a0 as text and returns its address in a0 and its length in a1.
.data
int_text: .space 16
.text
native_format_int:
    la t0, int_text
    addi t0, t0, 16
    mv t1, t0
    mv t2, a0
    bgez t2, native_format_int_1
    neg t2, t2
native_format_int_1:
    li t3, 10
native_format_int_2:
    remu t4, t2, t3
    addi t4, t4, 48
    addi t0, t0, -1
    sb t4, 0(t0)
    divu t2, t2, t3
    bnez t2, native_format_int_2
    bgez a0, native_format_int_3
    li t4, 45
    addi t0, t0, -1
    sb t4, 0(t0)
native_format_int_3:
    mv a0, t0
    sub a1, t1, t0
    ret
