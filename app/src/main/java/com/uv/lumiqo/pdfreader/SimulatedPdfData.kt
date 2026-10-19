package com.uv.lumiqo.pdfreader

data class PdfPage(
    val pageNumber: Int,
    val title: String,
    val text: String
)

data class Chapter(
    val title: String,
    val pageNumber: Int
)

data class SearchResult(
    val pageNumber: Int,
    val pageTitle: String,
    val snippet: String,
    val matchRange: IntRange
)

object SimulatedPdfData {
    val chapters = listOf(
        Chapter("Cover Page", 1),
        Chapter("Introduction to System Architectures", 10),
        Chapter("Clean Architecture & SOLID", 25),
        Chapter("Object-Oriented Concepts", 47),
        Chapter("Microservices & Cloud-Native", 60),
        Chapter("High Concurrency & Scaling", 75)
    )

    fun getPages(pdfName: String): List<PdfPage> {
        val pages = mutableListOf<PdfPage>()
        for (i in 1..84) {
            val title: String
            val text: String
            when {
                i == 1 -> {
                    title = "Modern Architecture Design"
                    text = "Modern Architecture Design: A Practical Guide to Software Engineering. First Edition. Published by Lumiqo Press. This book covers system patterns, SOLID principles, object-oriented concepts, microservices, and database scaling. Use the bottom navigation to explore contents, thumbnails, search text, or sketch annotations directly on pages."
                }
                i in 2..9 -> {
                    title = "System Architecture Foundations"
                    text = "Page $i. System architecture defines the structure and behavior of a software system. An architect must balance trade-offs between performance, reliability, and cost. Common patterns include layered architecture, event-driven systems, microkernels, and pipe-and-filter designs. In a modern Lumiqo reader, developers can easily read documentation with Dark, Light, or Sepia view options."
                }
                i in 10..24 -> {
                    title = "Clean Architecture & SOLID"
                    text = "Page $i. Clean Architecture by Robert C. Martin emphasizes the separation of concerns. By partitioning software into concentric rings (Entities, Use Cases, Controllers, Presenters), we build highly testable systems. The SOLID principles are critical here: Single Responsibility, Open-Closed, Liskov Substitution, Interface Segregation, and Dependency Inversion."
                }
                i in 25..46 -> {
                    title = "Software Design Patterns"
                    text = "Page $i. Design patterns are reusable solutions to common software design problems. Creational patterns include Singleton, Builder, and Factory Method. Structural patterns cover Adapter, Decorator, and Facade. Behavioral patterns include Observer, Strategy, and Command. Implementing these patterns ensures your code remains extensible and maintainable."
                }
                i == 47 -> {
                    title = "Object-Oriented Concepts"
                    text = "Java is a high-level, class-based, object-oriented programming language that is designed to have as few implementation dependencies as possible. This page (47) is part of the simulated document preview rendered inside the Lumiqo reader."
                }
                i in 48..59 -> {
                    title = "Object-Oriented Programming (OOP)"
                    text = "Page $i. Object-Oriented Programming (OOP) relies on four core concepts: Encapsulation (hiding data via access modifiers), Inheritance (reusing code through subclasses), Polymorphism (overloading and overriding methods), and Abstraction (defining interfaces and abstract classes). Java applications use these pillars to model real-world business domains."
                }
                i in 60..74 -> {
                    title = "Microservices & Cloud-Native"
                    text = "Page $i. Microservices break a monolithic application into small, independently deployable services. Communication is typically RESTful API or message brokers like Kafka. Key components include API Gateways, Service Discovery, and Circuit Breakers. Cloud-native platforms like Docker and Kubernetes are used to automate deployment and scaling."
                }
                else -> {
                    title = "High Concurrency & Scaling"
                    text = "Page $i. Designing for high concurrency requires understanding threads, locks, and asynchronous programming. Java's ExecutorService and Virtual Threads simplify managing thousands of concurrent tasks. Performance can be optimized using local and distributed memory caching (Redis, Ehcache), load balancers, and read-replicas for databases."
                }
            }
            pages.add(PdfPage(pageNumber = i, title = title, text = text))
        }
        return pages
    }

    fun search(pdfName: String, query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val pages = getPages(pdfName)
        val results = mutableListOf<SearchResult>()
        for (page in pages) {
            val content = page.text
            val index = content.indexOf(query, ignoreCase = true)
            if (index != -1) {
                // Generate snippet around the match
                val start = (index - 20).coerceAtLeast(0)
                val end = (index + query.length + 30).coerceAtMost(content.length)
                var prefix = content.substring(start, index)
                if (start > 0) prefix = "...$prefix"
                var suffix = content.substring(index + query.length, end)
                if (end < content.length) suffix = "$suffix..."
                val snippet = prefix + content.substring(index, index + query.length) + suffix
                
                // Recalculate match range in the snippet for highlighting
                val snippetMatchStart = prefix.length
                val snippetMatchEnd = snippetMatchStart + query.length
                
                results.add(
                    SearchResult(
                        pageNumber = page.pageNumber,
                        pageTitle = page.title,
                        snippet = snippet,
                        matchRange = snippetMatchStart until snippetMatchEnd
                    )
                )
            }
        }
        return results
    }
}
