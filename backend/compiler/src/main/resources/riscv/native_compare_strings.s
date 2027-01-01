# a0 = 1 if the strings at a0 and a1 have the same content, and 0 if not.
.text
native_compare_strings:
    beq a0, a1, native_compare_strings_2
    beqz a0, native_compare_strings_3
    beqz a1, native_compare_strings_3
    lw t0, 0(a0)
    lw t1, 0(a1)
    bne t0, t1, native_compare_strings_3
    add t0, a0, t0
native_compare_strings_1:
    bgeu a0, t0, native_compare_strings_2
    lbu t1, 4(a0)
    lbu t2, 4(a1)
    bne t1, t2, native_compare_strings_3
    addi a0, a0, 1
    addi a1, a1, 1
    j native_compare_strings_1
native_compare_strings_2:
    li a0, 1
    ret
native_compare_strings_3:
    li a0, 0
    ret
