# Reads a line with a number and returns it in fa0. Decimals are accepted only when a0 is not 0.
.text
native_read_number:
    mv t6, ra
    mv a5, a0
    jal native_read_line
    lw t2, 0(a0)
    addi t1, a0, 4
    add t2, t1, t2
    # t3: 1 for a negative number, t4: digits read, ft1: 0 or the power of ten of the decimals
    li t3, 0
    li t4, 0
    fcvt.d.w fa0, zero
    fcvt.d.w ft1, zero
    fcvt.d.w ft3, zero
    li t0, 10
    fcvt.d.w ft2, t0
native_read_number_1:
    jal native_read_number_9
    li t5, 32
    bne t0, t5, native_read_number_2
    addi t1, t1, 1
    j native_read_number_1
native_read_number_2:
    li t5, 45
    bne t0, t5, native_read_number_3
    li t3, 1
    addi t1, t1, 1
native_read_number_3:
    jal native_read_number_9
    addi t0, t0, -48
    li t5, 10
    bgeu t0, t5, native_read_number_5
    addi t4, t4, 1
    addi t1, t1, 1
    fcvt.d.w ft0, t0
    flt.d t5, ft3, ft1
    bnez t5, native_read_number_4
    fmul.d fa0, fa0, ft2
    fadd.d fa0, fa0, ft0
    j native_read_number_3
native_read_number_4:
    fmul.d ft1, ft1, ft2
    fdiv.d ft0, ft0, ft1
    fadd.d fa0, fa0, ft0
    j native_read_number_3
native_read_number_5:
    addi t0, t0, 48
    li t5, 46
    bne t0, t5, native_read_number_6
    beqz a5, native_read_number_8
    flt.d t5, ft3, ft1
    bnez t5, native_read_number_8
    li t0, 1
    fcvt.d.w ft1, t0
    addi t1, t1, 1
    j native_read_number_3
native_read_number_6:
    li t5, 32
    bne t0, t5, native_read_number_7
    addi t1, t1, 1
    jal native_read_number_9
    j native_read_number_6
native_read_number_7:
    bgez t0, native_read_number_8
    beqz t4, native_read_number_8
    beqz t3, native_read_number_10
    fneg.d fa0, fa0
    j native_read_number_10
native_read_number_8:
    j native_error_input
# t0: character at t1, or -1 at the end of the line
native_read_number_9:
    li t0, -1
    bgeu t1, t2, native_read_number_11
    lbu t0, 0(t1)
native_read_number_11:
    ret
native_read_number_10:
    jr t6
