void native_put() {
    if (H < HEAP_SIZE) goto L1;
    native_error_heap();
L1:
    t1 = P + 1;
    t2 = stack[(int)t1];
    heap[(int)H] = t2;
    H = H + 1;
    return;
}
