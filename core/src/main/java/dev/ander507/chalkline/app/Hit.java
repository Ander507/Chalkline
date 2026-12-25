package dev.ander507.chalkline.app;

import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Face;

/**
 * The visible block surface under the crosshair, from an ordinary block raycast along the camera direction.
 *
 * @param hx  exact hit position in the world
 * @param box outline shape of the targeted block
 * @param yaw camera yaw in degrees, Minecraft convention (0 = south, 90 = west)
 */
public record Hit(String dimension, int x, int y, int z, Face face, double hx, double hy, double hz, Box box, float yaw) { }
