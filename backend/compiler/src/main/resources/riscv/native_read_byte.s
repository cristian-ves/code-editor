# Next byte of the input in a0, or -1 at the end (system call 63, read).
.data
.align 2
in_position: .word 0
in_count: .word 0
in_buffer: .space 4096
.text
native_read_byte:
    la t0, in_position
    lw t1, 0(t0)
    lw t2, 4(t0)
    blt t1, t2, native_read_byte_1
    li a0, 0
    la a1, in_buffer
    li a2, 4096
    li a7, 63
    ecall
    blez a0, native_read_byte_2
    la t0, in_position
    sw a0, 4(t0)
    li t1, 0
native_read_byte_1:
    la t2, in_buffer
    add t2, t2, t1
    lbu a0, 0(t2)
    addi t1, t1, 1
    sw t1, 0(t0)
    ret
native_read_byte_2:
    li a0, -1
    ret
