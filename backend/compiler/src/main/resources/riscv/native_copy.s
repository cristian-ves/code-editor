# Copies a2 positions of 8 bytes from a1 to a0.
.text
native_copy:
    blez a2, native_copy_1
    fld ft0, 0(a1)
    fsd ft0, 0(a0)
    addi a0, a0, 8
    addi a1, a1, 8
    addi a2, a2, -1
    j native_copy
native_copy_1:
    ret
