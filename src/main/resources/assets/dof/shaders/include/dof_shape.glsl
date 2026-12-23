// Samples go in rings that follow the outline of the shape, 6 more in each ring,
// so they are evenly spread and the last ring draws a clean edge. A ring has six
// sides: they are straight in the hexagon and bent into arcs in the circle.
vec2 corner(int side) {
    float angle = float(side) * 3.14159265 / 3.0;
    return vec2(cos(angle), sin(angle));
}

// A point of the outline, for a shape of radius 1
vec2 outline(vec2 from, vec2 to, float along, bool hexagon) {
    vec2 point = mix(from, to, along);
    return hexagon ? point * 1.1 : normalize(point); // 1.1: same area as the circle
}
