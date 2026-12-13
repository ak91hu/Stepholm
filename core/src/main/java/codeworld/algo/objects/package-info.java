/**
 * Array-of-objects storage (spec 12, T16; CLRS 10.3): the same doubly linked nodes as the
 * sentinel list, but allocated from a fixed pool of {@code m} cells with an explicit free
 * list instead of a fresh node per INSERT.
 */
package codeworld.algo.objects;
