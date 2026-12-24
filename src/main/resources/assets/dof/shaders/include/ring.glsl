// The next corner of a hexagon around the center, 60 degrees further
vec2 nextCorner(vec2 corner) {
    return vec2(corner.x * 0.5 - corner.y * 0.8660254, corner.x * 0.8660254 + corner.y * 0.5);
}

// A point between two corners: on the straight side of the hexagon, or on the circle
vec2 outline(vec2 from, vec2 to, float along, bool hexagon) {
    vec2 point = mix(from, to, along);
    return hexagon ? point * 1.1 : normalize(point); // 1.1: same area as the circle
}
