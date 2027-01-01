# Copies a1 bytes from a0 to a new string and returns its address in a0.
.text
native_new_string:
    mv t5, ra
    mv a3, a0
    addi a0, a1, 11
    srli a0, a0, 3
    jal native_alloc
    sw a1, 0(a0)
    addi t1, a0, 4
    add t2, t1, a1
native_new_string_1:
    bgeu t1, t2, native_new_string_2
    lbu t3, 0(a3)
    sb t3, 0(t1)
    addi a3, a3, 1
    addi t1, t1, 1
    j native_new_string_1
native_new_string_2:
    jr t5
