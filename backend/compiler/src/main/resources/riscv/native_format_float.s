# Writes fa0 with up to four rounded decimals, and one at least. Returns its address in a0 and its length in a1.
.data
float_text: .space 320
text_infinite: .ascii "inf"
.align 3
largest_printed: .double 1.0e300
ten: .double 10.0
ten_thousand: .double 10000.0
one_half: .double 0.5
.text
native_format_float:
    mv t5, ra
    la t1, float_text
    fcvt.d.w ft0, zero
    fle.d t0, ft0, fa0
    bnez t0, native_format_float_1
    li t2, 45
    sb t2, 0(t1)
    addi t1, t1, 1
    fneg.d fa0, fa0
native_format_float_1:
    la t0, largest_printed
    fld ft1, 0(t0)
    fle.d t0, fa0, ft1
    bnez t0, native_format_float_2
    la t0, text_infinite
    lbu t2, 0(t0)
    sb t2, 0(t1)
    lbu t2, 1(t0)
    sb t2, 1(t1)
    lbu t2, 2(t0)
    sb t2, 2(t1)
    addi t1, t1, 3
    j native_format_float_9
native_format_float_2:
    # ft2: integer part, t2: the four decimals
    fmv.d ft1, fa0
    jal native_truncate
    fmv.d ft2, fa0
    fsub.d ft3, ft1, ft2
    la t0, ten_thousand
    fld ft4, 0(t0)
    fmul.d ft3, ft3, ft4
    la t0, one_half
    fld ft4, 0(t0)
    fadd.d ft3, ft3, ft4
    fcvt.w.d t2, ft3, rtz
    li t3, 10000
    blt t2, t3, native_format_float_3
    li t2, 0
    li t0, 1
    fcvt.d.w ft4, t0
    fadd.d ft2, ft2, ft4
native_format_float_3:
    # ft5: power of ten of the first digit
    la t0, ten
    fld ft4, 0(t0)
    li t0, 1
    fcvt.d.w ft5, t0
    fmv.d ft7, ft5
native_format_float_4:
    fdiv.d ft6, ft2, ft5
    flt.d t0, ft6, ft4
    bnez t0, native_format_float_5
    fmul.d ft5, ft5, ft4
    j native_format_float_4
native_format_float_5:
    fdiv.d ft6, ft2, ft5
    fcvt.w.d t3, ft6, rtz
    li t4, 10
    blt t3, t4, native_format_float_6
    li t3, 9
native_format_float_6:
    addi t4, t3, 48
    sb t4, 0(t1)
    addi t1, t1, 1
    fcvt.d.w ft6, t3
    fmul.d ft6, ft6, ft5
    fsub.d ft2, ft2, ft6
    fdiv.d ft5, ft5, ft4
    fle.d t0, ft7, ft5
    bnez t0, native_format_float_5
    li t4, 46
    sb t4, 0(t1)
    addi t1, t1, 1
    li t3, 1000
    li t6, 10
native_format_float_7:
    div t4, t2, t3
    addi t4, t4, 48
    sb t4, 0(t1)
    addi t1, t1, 1
    rem t2, t2, t3
    div t3, t3, t6
    bgtz t2, native_format_float_7
native_format_float_9:
    la a0, float_text
    sub a1, t1, a0
    jr t5
