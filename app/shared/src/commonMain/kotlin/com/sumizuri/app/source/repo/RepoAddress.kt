package com.sumizuri.app.source.repo

import com.sumizuri.app.data.net.siteNameOf

// The page of a repo on GitHub, or of a branch or a file in it.
private val GitHubPage = Regex(
    "https?://(?:www\\.)?github\\.com/([^/]+)/([^/?#]+)(?:/(?:tree|blob|raw)/([^?#]+?))?/?",
    RegexOption.IGNORE_CASE,
)

// The files of a repo on GitHub, with the branch and the folder after its name.
private val GitHubFiles = Regex(
    "https?://raw\\.githubusercontent\\.com/([^/]+)/([^/]+)/(?:refs/heads/)?([^?#]+?)/?",
    RegexOption.IGNORE_CASE,
)

// A repo on GitHub written short, as its owner and its name. An owner never has a dot, which a site always has.
private val ShortName = Regex("[\\w-]+/[\\w.-]+")

private const val IndexName = "/versioning.json"

// The names the main branch of a repo goes by.
private val MainBranches = setOf("head", "main", "master")

// A repo on GitHub: its owner, its name, and the branch with the folder after it, which is empty when the address names none.
private class GitHubRepo(val owner: String, val name: String, val place: String)

private fun gitHubRepoOf(url: String): GitHubRepo? {
    val plain = url.trim().removeSuffix("/").removeSuffix(IndexName)
    val (owner, name, place) = (GitHubPage.matchEntire(plain) ?: GitHubFiles.matchEntire(plain))?.destructured
        ?: return null
    return GitHubRepo(owner, name.removeSuffix(".git"), place)
}

// The address of a repo as the person typed it, made whole: a site without its https and a repo on GitHub written as owner/name are understood too. Null when it is no address.
fun repoAddressOf(typed: String): String? {
    val text = typed.trim()
    return when {
        text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true) -> text
        text.isEmpty() || "://" in text || text.any(Char::isWhitespace) -> null
        ShortName.matches(text.trimEnd('/')) -> "https://github.com/${text.trimEnd('/')}"
        '.' in text.substringBefore('/') -> "https://$text"
        else -> null
    }
}

// Where GitHub gives the files of a repo whose page was pasted, or null for any other address.
internal fun filesOnGitHub(url: String): String? {
    if (!GitHubPage.matches(url.trim())) return null
    val repo = gitHubRepoOf(url) ?: return null
    return "https://raw.githubusercontent.com/${repo.owner}/${repo.name}/${repo.place.ifEmpty { "HEAD" }}"
}

// The places the index of a repo may be, the likely ones first: under its usual name as the format lays a repo out, the address as it is, and then where a list of extensions in JARs is kept.
internal fun indexPlaces(url: String): List<String> {
    val typed = url.trim()
    val files = filesOnGitHub(typed)
    val whole = files ?: typed
    val name = whole.substringBefore('?').substringBefore('#').lowercase()
    if (name.endsWith(".pb") || name.endsWith(".json")) {
        // The list older phone apps read lies beside the one that names the JARs.
        val folder = whole.substringBeforeLast('/')
        return if (name.endsWith(
                "/index.min.json",
            )
        ) {
            listOf("$folder/index.pb", "$folder/index.json", whole)
        } else {
            listOf(whole)
        }
    }
    // A repo of extensions keeps its list on a branch of its own.
    val listBranch = files?.takeIf { gitHubRepoOf(typed)?.place.isNullOrEmpty() }?.let {
        it.removeSuffix("HEAD") +
            "repo"
    }
    return listOfNotNull(
        files?.let { "$it/versioning.json" },
        "${typed.trimEnd('/')}/versioning.json",
        typed,
        "${listBranch ?: whole.trimEnd('/')}/index.pb",
    )
}

// What stands for a repo however its address is written: with a slash or the name of the index at its end, and on GitHub as its page or as its files.
fun repoKey(url: String): String {
    val repo = gitHubRepoOf(url) ?: return url
        .trim()
        .trimEnd('/')
        .removeSuffix(IndexName)
        .trimEnd('/')
        .lowercase()
    val place = repo.place
        .lowercase()
        .takeIf { it !in MainBranches }
        .orEmpty()
    return "github:${repo.owner}/${repo.name}".lowercase() + if (place.isEmpty()) "" else "/$place"
}

// Whether two addresses are of one repo.
fun sameRepo(a: String?, b: String?): Boolean = a == b || (a != null && b != null && repoKey(a) == repoKey(b))

// Where a repo is from, as a person reads it: the owner and the name on GitHub, or the site.
fun repoPlaceOf(url: String): String = gitHubRepoOf(url)?.let { "${it.owner}/${it.name}" } ?: siteNameOf(url)
