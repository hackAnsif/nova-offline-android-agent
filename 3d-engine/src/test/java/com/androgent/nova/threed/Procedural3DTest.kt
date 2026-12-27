package com.androgent.nova.threed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Procedural3DTest {
    @Test
    fun generatesTeaCupObjAndValidGlbHeader() {
        val cup = Procedural3DGenerator.createTeaCup()
        assertTrue(cup.vertices.size > 200)
        assertTrue(cup.triangles.size > 300)

        val obj = cup.toObj()
        assertTrue(obj.contains("o tea_cup"))
        assertTrue(obj.contains("v "))
        assertTrue(obj.contains("f "))

        val glb = cup.toGlbBytes()
        assertTrue(glb.size > 1000)
        // Magic bytes "glTF"
        assertEquals('g'.code.toByte(), glb[0])
        assertEquals('l'.code.toByte(), glb[1])
        assertEquals('T'.code.toByte(), glb[2])
        assertEquals('F'.code.toByte(), glb[3])
    }

    @Test
    fun generatesAllSupportedProceduralShapes() {
        val shapes = listOf("cube", "sphere", "cylinder", "cup", "vase", "gear")
        for (shape in shapes) {
            val mesh = Procedural3DGenerator.generate(shape)
            assertTrue("Expected vertices for $shape", mesh.vertices.isNotEmpty())
            assertTrue("Expected triangles for $shape", mesh.triangles.isNotEmpty())
            assertTrue("Expected OBJ output for $shape", mesh.toObj().contains("v "))
        }
    }
}
