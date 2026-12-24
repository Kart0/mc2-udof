// A small circle is full with fewer points: a ring every four or five pixels, up to the chosen quality
int ringsFor(float radius) {
    return clamp(int(ceil(radius / 4.5)), 2, samples);
}

// The same point 60 degrees further. The shape repeats there and on the opposite side: working out one
// point and turning it is much cheaper than working out the six
vec2 turned(vec2 point) {
    return vec2(point.x * 0.5 - point.y * 0.8660254, point.x * 0.8660254 + point.y * 0.5);
}

// A point of the first side: on the straight side of a hexagon, or on the circle
vec2 outline(float along, bool hexagon) {
    vec2 point = vec2(1.0 - along * 0.5, along * 0.8660254);
    return hexagon ? point * 1.1 : normalize(point); // 1.1: same area as the circle
}
