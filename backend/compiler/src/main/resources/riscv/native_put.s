# Prints the byte in a0. It waits in out_buffer until the buffer is full or the program ends.
# native_put and native_flush only change a0-a2, a7 and t0-t2.
.data
.align 2
out_count: .word 0
out_buffer: .space 4096
.text
native_put:
    la t0, out_count
    lw t1, 0(t0)
    la t2, out_buffer
    add t2, t2, t1
    sb a0, 0(t2)
    addi t1, t1, 1
    sw t1, 0(t0)
    li t2, 4096
    bne t1, t2, native_put_1
    j native_flush
native_put_1:
    ret
