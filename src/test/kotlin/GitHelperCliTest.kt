import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * End-to-end tests: build a sandbox of real git repositories in known states,
 * run CLI commands against it and check the printed output.
 *
 * Layout:
 *   <sandbox>/remotes/<name>.git   bare repos acting as origins (not scanned)
 *   <sandbox>/repos/<name>         working repos the tool scans
 *
 * States under repos/:
 *   clean-repo      in sync with origin, working tree clean
 *   modified-repo   a tracked file modified (unstaged)
 *   staged-repo     a new file staged but not committed
 *   untracked-repo  an untracked file present
 *   unpushed-repo   one local commit ahead of origin, working tree clean
 *   feature-repo    checked out on a non-main branch (feature/x)
 *   master-repo     checked out on 'master' (counts as a main branch)
 */
class GitHelperCliTest {
    @TempDir
    lateinit var sandbox: File

    private lateinit var repos: File
    private lateinit var remotes: File

    private data class CliResult(val exitCode: Int, val output: String)

    @BeforeEach
    fun buildFixtures() {
        repos = File(sandbox, "repos").apply { mkdirs() }
        remotes = File(sandbox, "remotes").apply { mkdirs() }

        newRepo("clean-repo")

        newRepo("modified-repo").also { File(it, "README.md").appendText("an unstaged change\n") }

        newRepo("staged-repo").also {
            File(it, "staged.txt").writeText("new\n")
            git(it, "add", "staged.txt")
        }

        newRepo("untracked-repo").also { File(it, "untracked.txt").writeText("untracked\n") }

        newRepo("unpushed-repo").also {
            File(it, "README.md").appendText("local only\n")
            git(it, "add", "README.md")
            git(it, "commit", "-q", "-m", "local commit not yet pushed")
        }

        newRepo("feature-repo", branch = "feature/x")
        newRepo("master-repo", branch = "master")
    }

    // --- status ---------------------------------------------------------------

    @Test
    fun `status lists every repository`() {
        val out = cli("status").output
        listOf("clean-repo", "modified-repo", "staged-repo", "untracked-repo", "unpushed-repo")
            .forEach { assertContains(out, it) }
    }

    @Test
    fun `status reports clean-repo as clean and in sync`() {
        val out = cli("status").output
        // clean-repo's block: from its header line up to and including its "Unpushed commits" line.
        val lines = out.lines().dropWhile { "clean-repo (" !in it }
        val block = lines.take(lines.indexOfFirst { "Unpushed commits" in it } + 1).joinToString("\n")
        assertContains(block, "Uncommitted changes: NO")
        assertContains(block, "Unpushed commits: NO")
    }

    // --- uncommitted ----------------------------------------------------------

    @Test
    fun `uncommitted reports only repos with a dirty working tree`() {
        val out = cli("uncommitted").output
        assertContains(out, "modified-repo (")
        assertContains(out, "staged-repo (")
        assertContains(out, "untracked-repo (")
        assertNotContains(out, "clean-repo (")
        assertNotContains(out, "unpushed-repo (")
    }

    // --- unpushed -------------------------------------------------------------

    @Test
    fun `unpushed reports only repos ahead of their origin`() {
        val out = cli("unpushed").output
        assertContains(out, "unpushed-repo (")
        assertContains(out, "local commit not yet pushed")
        assertNotContains(out, "clean-repo (")
    }

    // --- branches -------------------------------------------------------------

    @Test
    fun `branches lists the current branch of every repo`() {
        val out = cli("branches").output
        assertContains(out, "Branch: main")
        assertContains(out, "Branch: feature/x")
        assertContains(out, "Branch: master")
        assertContains(out, "feature-repo (")
    }

    @Test
    fun `branches --not-main lists only repos off the main branch`() {
        val out = cli("branches", "--not-main").output
        assertContains(out, "feature-repo (")
        assertNotContains(out, "clean-repo (")
        assertNotContains(out, "master-repo (")
    }

    @Test
    fun `branches --main lists only repos on main or master`() {
        val out = cli("branches", "--main").output
        assertContains(out, "clean-repo (")
        assertContains(out, "master-repo (")
        assertNotContains(out, "feature-repo (")
    }

    @Test
    fun `branches flag may come before the base directory`() {
        val result = captureOutput { runCli(arrayOf("branches", "--main", repos.absolutePath)) }
        assertEquals(0, result.exitCode)
        assertContains(result.output, "master-repo (")
        assertNotContains(result.output, "feature-repo (")
    }

    @Test
    fun `branches with --main and --not-main is an error`() {
        val result = cli("branches", "--main", "--not-main")
        assertContains(result.output, "mutually exclusive")
        assertEquals(1, result.exitCode)
    }

    // --- fetch / push ---------------------------------------------------------

    @Test
    fun `fetch succeeds for all repos`() {
        val out = cli("fetch").output
        assertContains(out, "Success")
        assertNotContains(out, "Failed")
    }

    @Test
    fun `push skips dirty repos and pushes clean ones`() {
        val out = cli("push").output
        assertContains(out, "modified-repo: Has uncommitted changes, skipping push")
        assertContains(out, "staged-repo: Has uncommitted changes, skipping push")
        assertContains(out, "untracked-repo: Has uncommitted changes, skipping push")
        assertContains(out, "Success")

        assertNotContains(cli("unpushed").output, "unpushed-repo (")
    }

    // --- usage ----------------------------------------------------------------

    @Test
    fun `unknown command prints usage and fails`() {
        val result = captureOutput { runCli(arrayOf("nope")) }
        assertContains(result.output, "Usage:")
        assertEquals(1, result.exitCode)
    }

    // --- helpers --------------------------------------------------------------

    /** Runs `<command> <repos dir> <extra...>` and captures stdout. */
    private fun cli(command: String, vararg extra: String): CliResult =
        captureOutput { runCli(arrayOf(command, repos.absolutePath, *extra)) }

    private fun captureOutput(block: () -> Int): CliResult {
        val buffer = ByteArrayOutputStream()
        val original = System.out
        System.setOut(PrintStream(buffer, true, Charsets.UTF_8))
        val exitCode = try {
            block()
        } finally {
            System.setOut(original)
        }
        return CliResult(exitCode, buffer.toString(Charsets.UTF_8))
    }

    /** Bare remote + working clone with one pushed commit on [branch], clean and in sync. */
    private fun newRepo(name: String, branch: String = "main"): File {
        val bare = File(remotes, "$name.git")
        val work = File(repos, name)
        git(sandbox, "init", "--bare", "-q", bare.absolutePath)
        git(sandbox, "init", "-q", "-b", branch, work.absolutePath)
        File(work, "README.md").writeText("# $name\n")
        git(work, "add", "README.md")
        git(work, "commit", "-q", "-m", "initial commit")
        git(work, "remote", "add", "origin", bare.absolutePath)
        git(work, "push", "-q", "-u", "origin", branch)
        return work
    }

    /** Runs git with a fixed identity and no signing, so the user's config doesn't leak in. */
    private fun git(dir: File, vararg args: String) {
        val command = listOf(
            "git", "-c", "user.name=Test", "-c", "user.email=test@example.com",
            "-c", "commit.gpgsign=false", "-c", "init.defaultBranch=main",
        ) + args
        val process = ProcessBuilder(command).directory(dir).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { "git ${args.joinToString(" ")} failed: $output" }
    }

    private fun assertContains(text: String, expected: String) =
        assertTrue(expected in text, "Expected output to contain \"$expected\" but was:\n$text")

    private fun assertNotContains(text: String, unexpected: String) =
        assertFalse(unexpected in text, "Expected output NOT to contain \"$unexpected\" but was:\n$text")
}
