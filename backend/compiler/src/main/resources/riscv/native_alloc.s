# Reserves a0 positions of 8 bytes at the end of the heap and returns their address in a0. They start in 0.
.text
native_alloc:
    li t0, 0x80000
    bgeu a0, t0, native_alloc_1
    slli t0, a0, 3
    mv a0, s1
    add s1, s1, t0
    bgtu s1, s2, native_alloc_1
    ret
native_alloc_1:
    j native_error_heap
