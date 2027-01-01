# Joins the strings at a0 and a1 in a new one. A null string counts as "null".
.data
.align 2
string_null: .word 4
    .ascii "null"
.text
native_concat:
    mv t6, ra
    bnez a0, native_concat_1
    la a0, string_null
native_concat_1:
    bnez a1, native_concat_2
    la a1, string_null
native_concat_2:
    mv a3, a0
    mv a4, a1
    lw t3, 0(a3)
    lw t4, 0(a4)
    add t5, t3, t4
    addi a0, t5, 11
    srli a0, a0, 3
    jal native_alloc
    sw t5, 0(a0)
    addi t1, a0, 4
    addi a3, a3, 4
    add t2, t1, t3
    jal native_concat_3
    addi a3, a4, 4
    add t2, t1, t4
    jal native_concat_3
    jr t6
# Copies bytes from a3 to t1 until t2.
native_concat_3:
    bgeu t1, t2, native_concat_4
    lbu t0, 0(a3)
    sb t0, 0(t1)
    addi a3, a3, 1
    addi t1, t1, 1
    j native_concat_3
native_concat_4:
    ret
