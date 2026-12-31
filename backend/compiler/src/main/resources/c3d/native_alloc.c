void native_alloc() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = H + t2;
    if (t3 < HEAP_SIZE) goto L1;
    native_error_heap();
L1:
    stack[(int)P] = H;
    H = t3;
    return;
}
