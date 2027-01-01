void native_int_to_string() {
    stack[(int)P] = H;
    t1 = P + 1;
    t2 = stack[(int)t1];
    t3 = P + 3;
    stack[(int)t3] = t2;
    P = P + 2;
    native_append_number();
    P = P - 2;
    stack[(int)t3] = -1;
    P = P + 2;
    native_put();
    P = P - 2;
    return;
}
