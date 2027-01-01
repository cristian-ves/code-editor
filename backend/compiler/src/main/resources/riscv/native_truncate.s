# Drops the decimals of fa0. From 2^52 on, a number has none. Changes ft8-ft11 and t0.
.data
.align 3
limit_decimals: .double 4503599627370496.0
half_digits: .double 2097152.0
.text
native_truncate:
    fabs.d ft8, fa0
    la t0, limit_decimals
    fld ft9, 0(t0)
    fle.d t0, ft9, ft8
    bnez t0, native_truncate_1
    la t0, half_digits
    fld ft9, 0(t0)
    fdiv.d ft10, ft8, ft9
    fcvt.w.d t0, ft10, rtz
    fcvt.d.w ft10, t0
    fmul.d ft10, ft10, ft9
    fsub.d ft11, ft8, ft10
    fcvt.w.d t0, ft11, rtz
    fcvt.d.w ft11, t0
    fadd.d ft8, ft10, ft11
native_truncate_1:
    fsgnj.d fa0, ft8, fa0
    ret
