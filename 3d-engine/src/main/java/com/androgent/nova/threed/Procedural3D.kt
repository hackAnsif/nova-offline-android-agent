package com.androgent.nova.threed

import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class Vec3(val x: Float, val y: Float, val z: Float)
data class Triangle(val a: Int, val b: Int, val c: Int)

data class Mesh3D(
    val name: String,
    val vertices: List<Vec3>,
    val triangles: List<Triangle>
) {
    fun toObj(): String = buildString {
        appendLine("# Generated offline by ANDROGENT (NOVA) 3D Engine")
        appendLine("o $name")
        for (v in vertices) {
            appendLine("v %.5f %.5f %.5f".format(v.x, v.y, v.z))
        }
        for (t in triangles) {
            // OBJ indices are 1-based
            appendLine("f ${t.a + 1} ${t.b + 1} ${t.c + 1}")
        }
    }

    /**
     * Exports a valid binary glTF 2.0 (.glb) container containing POSITION float32 buffer
     * and uint32 triangle index buffer so external 3D apps can open it immediately offline.
     */
    fun toGlbBytes(): ByteArray {
        val posBytes = ByteBuffer.allocate(vertices.size * 12).order(ByteOrder.LITTLE_ENDIAN)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        for (v in vertices) {
            posBytes.putFloat(v.x); posBytes.putFloat(v.y); posBytes.putFloat(v.z)
            if (v.x < minX) minX = v.x; if (v.x > maxX) maxX = v.x
            if (v.y < minY) minY = v.y; if (v.y > maxY) maxY = v.y
            if (v.z < minZ) minZ = v.z; if (v.z > maxZ) maxZ = v.z
        }

        val idxBytes = ByteBuffer.allocate(triangles.size * 12).order(ByteOrder.LITTLE_ENDIAN)
        for (t in triangles) {
            idxBytes.putInt(t.a); idxBytes.putInt(t.b); idxBytes.putInt(t.c)
        }

        val posLen = posBytes.capacity()
        val idxLen = idxBytes.capacity()
        val binLenRaw = posLen + idxLen
        val binPad = (4 - (binLenRaw % 4)) % 4
        val binLen = binLenRaw + binPad

        val jsonStr = """{"asset":{"version":"2.0","generator":"ANDROGENT-NOVA-3D"},"scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0,"name":"$name"}],"meshes":[{"name":"$name","primitives":[{"attributes":{"POSITION":0},"indices":1}]}],"buffers":[{"byteLength":$binLenRaw}],"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":$posLen,"target":34962},{"buffer":0,"byteOffset":$posLen,"byteLength":$idxLen,"target":34963}],"accessors":[{"bufferView":0,"componentType":5126,"count":${vertices.size},"type":"VEC3","min":[$minX,$minY,$minZ],"max":[$maxX,$maxY,$maxZ]},{"bufferView":1,"componentType":5125,"count":${triangles.size * 3},"type":"SCALAR"}]}"""
        val jsonUtf8 = jsonStr.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (jsonUtf8.size % 4)) % 4
        val jsonLen = jsonUtf8.size + jsonPad

        val totalLen = 12 + 8 + jsonLen + 8 + binLen
        val out = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        // GLB Header
        out.putInt(0x46546C67) // "glTF"
        out.putInt(2)          // version 2
        out.putInt(totalLen)
        // JSON Chunk
        out.putInt(jsonLen)
        out.putInt(0x4E4F534A) // "JSON"
        out.put(jsonUtf8)
        repeat(jsonPad) { out.put(0x20.toByte()) }
        // BIN Chunk
        out.putInt(binLen)
        out.putInt(0x004E4942) // "BIN\0"
        out.put(posBytes.array())
        out.put(idxBytes.array())
        repeat(binPad) { out.put(0.toByte()) }
        return out.array()
    }
}

object Procedural3DGenerator {
    fun generate(shape: String): Mesh3D = when (shape.lowercase()) {
        "cube" -> createCube()
        "sphere" -> createSphere()
        "cylinder" -> createCylinder()
        "vase" -> createVase()
        "gear" -> createGear()
        "cup", "teacup", "tea_cup" -> createTeaCup()
        else -> createTeaCup()
    }

    fun createCube(size: Float = 1f): Mesh3D {
        val h = size / 2f
        val v = listOf(
            Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h),
            Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(-h, h, -h)
        )
        val t = listOf(
            Triangle(0, 1, 2), Triangle(0, 2, 3),
            Triangle(5, 4, 7), Triangle(5, 7, 6),
            Triangle(4, 0, 3), Triangle(4, 3, 7),
            Triangle(1, 5, 6), Triangle(1, 6, 2),
            Triangle(3, 2, 6), Triangle(3, 6, 7),
            Triangle(4, 5, 1), Triangle(4, 1, 0)
        )
        return Mesh3D("cube", v, t)
    }

    fun createSphere(radius: Float = 0.6f, latSegs: Int = 14, lonSegs: Int = 20): Mesh3D {
        val verts = mutableListOf<Vec3>()
        val tris = mutableListOf<Triangle>()
        for (i in 0..latSegs) {
            val theta = (i * PI / latSegs).toFloat()
            val y = radius * cos(theta)
            val r = radius * sin(theta)
            for (j in 0 until lonSegs) {
                val phi = (j * 2.0 * PI / lonSegs).toFloat()
                verts.add(Vec3(r * cos(phi), y, r * sin(phi)))
            }
        }
        for (i in 0 until latSegs) {
            for (j in 0 until lonSegs) {
                val next = (j + 1) % lonSegs
                val a = i * lonSegs + j
                val b = i * lonSegs + next
                val c = (i + 1) * lonSegs + j
                val d = (i + 1) * lonSegs + next
                tris.add(Triangle(a, c, b))
                tris.add(Triangle(b, c, d))
            }
        }
        return Mesh3D("sphere", verts, tris)
    }

    fun createCylinder(radius: Float = 0.45f, height: Float = 1.0f, segs: Int = 24): Mesh3D =
        lathe(
            name = "cylinder",
            profile = listOf(0f to 0f, radius to 0f, radius to height, 0f to height),
            segs = segs
        )

    fun createVase(segs: Int = 28): Mesh3D = lathe(
        name = "vase",
        profile = listOf(
            0.0f to 0.0f,
            0.35f to 0.0f,
            0.48f to 0.28f,
            0.55f to 0.55f,
            0.32f to 0.92f,
            0.24f to 1.15f,
            0.34f to 1.32f,
            0.30f to 1.32f,
            0.21f to 1.12f
        ),
        segs = segs
    )

    fun createTeaCup(segs: Int = 28): Mesh3D {
        // Lathe cup body (outer + inner wall + base)
        val profile = listOf(
            0.0f to 0.0f,
            0.32f to 0.0f,
            0.36f to 0.06f,
            0.44f to 0.35f,
            0.48f to 0.68f,
            0.52f to 0.80f,
            0.48f to 0.81f,
            0.43f to 0.66f,
            0.39f to 0.35f,
            0.30f to 0.08f,
            0.0f to 0.08f
        )
        val body = lathe("tea_cup", profile, segs)
        val verts = body.vertices.toMutableList()
        val tris = body.triangles.toMutableList()

        // Add curved D-shaped handle along +X side
        val handleSteps = 12
        val tubeSegs = 8
        val tubeRadius = 0.055f
        val baseIndex = verts.size
        for (i in 0..handleSteps) {
            val u = i.toFloat() / handleSteps
            val angle = -PI / 2 + u * PI
            val cx = 0.45f + (0.28f * cos(angle)).toFloat()
            val cy = 0.44f + (0.25f * sin(angle)).toFloat()
            for (j in 0 until tubeSegs) {
                val phi = (j * 2.0 * PI / tubeSegs).toFloat()
                val vx = cx + tubeRadius * cos(phi) * 0.6f
                val vy = cy + tubeRadius * cos(phi) * 0.3f
                val vz = tubeRadius * sin(phi)
                verts.add(Vec3(vx, vy, vz))
            }
        }
        for (i in 0 until handleSteps) {
            for (j in 0 until tubeSegs) {
                val next = (j + 1) % tubeSegs
                val a = baseIndex + i * tubeSegs + j
                val b = baseIndex + i * tubeSegs + next
                val c = baseIndex + (i + 1) * tubeSegs + j
                val d = baseIndex + (i + 1) * tubeSegs + next
                tris.add(Triangle(a, b, c))
                tris.add(Triangle(b, d, c))
            }
        }
        return Mesh3D("tea_cup", verts, tris)
    }

    fun createGear(teeth: Int = 12, innerR: Float = 0.2f, outerR: Float = 0.65f, thickness: Float = 0.2f): Mesh3D {
        val verts = mutableListOf<Vec3>()
        val tris = mutableListOf<Triangle>()
        val steps = teeth * 2
        for (z in listOf(-thickness / 2f, thickness / 2f)) {
            for (i in 0 until steps) {
                val angle = (i * 2.0 * PI / steps).toFloat()
                val r = if (i % 2 == 0) outerR else outerR * 0.82f
                verts.add(Vec3(r * cos(angle), z, r * sin(angle)))
            }
            for (i in 0 until steps) {
                val angle = (i * 2.0 * PI / steps).toFloat()
                verts.add(Vec3(innerR * cos(angle), z, innerR * sin(angle)))
            }
        }
        val ring = steps
        for (i in 0 until steps) {
            val next = (i + 1) % steps
            // Top face
            tris.add(Triangle(ring * 2 + i, ring * 2 + next, ring * 3 + i))
            tris.add(Triangle(ring * 2 + next, ring * 3 + next, ring * 3 + i))
            // Outer rim
            tris.add(Triangle(i, next, ring * 2 + i))
            tris.add(Triangle(next, ring * 2 + next, ring * 2 + i))
        }
        return Mesh3D("gear", verts, tris)
    }

    private fun lathe(name: String, profile: List<Pair<Float, Float>>, segs: Int): Mesh3D {
        val verts = mutableListOf<Vec3>()
        val tris = mutableListOf<Triangle>()
        for ((r, y) in profile) {
            for (s in 0 until segs) {
                val phi = (s * 2.0 * PI / segs).toFloat()
                verts.add(Vec3(r * cos(phi), y, r * sin(phi)))
            }
        }
        for (p in 0 until profile.size - 1) {
            for (s in 0 until segs) {
                val next = (s + 1) % segs
                val a = p * segs + s
                val b = p * segs + next
                val c = (p + 1) * segs + s
                val d = (p + 1) * segs + next
                tris.add(Triangle(a, b, c))
                tris.add(Triangle(b, d, c))
            }
        }
        return Mesh3D(name, verts, tris)
    }
}

class Generate3DAssetTool(private val outputDir: File) : LocalTool {
    init {
        if (!outputDir.exists()) outputDir.mkdirs()
    }

    override val definition = ToolDefinition(
        name = "generate_3d_asset",
        description = "Generate a procedural 3D model locally (cube, sphere, cylinder, cup, vase, gear) and export as OBJ or GLB",
        category = ToolCategory.MODELING_3D,
        parameters = listOf(
            ToolParameter("shape", ParameterType.STRING, "3D primitive or object", enumValues = listOf("cube", "sphere", "cylinder", "cup", "vase", "gear")),
            ToolParameter("format", ParameterType.STRING, "Export format", required = false, enumValues = listOf("obj", "glb"))
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val shape = arguments["shape"]?.lowercase() ?: "cup"
        val format = arguments["format"]?.lowercase() ?: "obj"
        val mesh = Procedural3DGenerator.generate(shape)
        val file = File(outputDir, "androgent_${mesh.name}_${System.currentTimeMillis()}.$format")
        if (format == "glb") {
            file.writeBytes(mesh.toGlbBytes())
        } else {
            file.writeText(mesh.toObj())
        }
        return ToolResult(
            toolName = definition.name,
            success = true,
            message = "Generated 3D ${mesh.name} (${mesh.vertices.size} vertices, ${mesh.triangles.size} triangles) exported to ${file.name}. Ready to share or open in a compatible 3D viewer/editor.",
            data = mapOf(
                "path" to file.absolutePath,
                "format" to format,
                "vertices" to mesh.vertices.size.toString(),
                "triangles" to mesh.triangles.size.toString()
            )
        )
    }
}
