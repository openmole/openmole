/*
 * Copyright (C) 2010 Romain Reuillon
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.openmole.core.fileservice

import java.io.File
import java.util.concurrent.TimeUnit
import com.google.common.cache.*
import org.openmole.core.preference.{Preference, PreferenceLocation}
import org.openmole.core.threadprovider.{ThreadProvider, Updater}
import org.openmole.tool.hash.*
import org.openmole.core.workspace.*
import org.openmole.tool.cache.AssociativeCache
import org.openmole.tool.hash.*
import org.openmole.tool.archive.*
import org.openmole.tool.file.*
import org.openmole.tool.thread.*
import squants.*
import squants.time.TimeConversions.*

import java.util
import scala.collection.mutable.{ListBuffer, WeakHashMap}
import scala.ref.{PhantomReference, ReferenceQueue, WeakReference}

object FileService:
  val GCInterval = PreferenceLocation("FileService", "GCInterval", Some(1 minutes))

  val hashCacheSize = PreferenceLocation("FileService", "HashCacheSize", Some(1000L))
  val hashCacheTime = PreferenceLocation("FileService", "HashCacheTime", Some(10 minutes))

  val archiveCacheSize = PreferenceLocation("FileService", "ArchiveCacheSize", Some(1000L))
  val archiveCacheTime = PreferenceLocation("FileService", "ArchiveCacheTime", Some(10 minutes))

  def apply()(using Preference, ThreadProvider) =
    val fs = new FileService
    start(fs)
    fs

  def start(fileService: FileService)(implicit preference: Preference, threadProvider: ThreadProvider): Unit =
    fileService.emptyDeleter.start(threadProvider)
    Updater.delay(fileService.gc, preference(FileService.GCInterval))

  class FileWithGC(path: String, fileService: FileService) extends java.io.File(path):
    override protected def finalize() = fileService.asynchronousRemove(new java.io.File(getPath))

  def stub() = apply()(using Preference.stub(), ThreadProvider.stub())

  def hashNoCache(file: File, hashType: HashType = HashType.default)(using TmpDirectory, FileService) =
    summon[FileService].hashNoCache(file, hashType)

object FileServiceCache:
  def apply()(implicit preference: Preference) = new FileServiceCache()

class FileServiceCache(implicit preference: Preference):
  private[fileservice] val hashCache =
    CacheBuilder.newBuilder.maximumSize(preference(FileService.hashCacheSize)).
      expireAfterAccess(preference(FileService.hashCacheTime).millis, TimeUnit.MILLISECONDS).
      build[(HashType, String), Hash]()

  private[fileservice] val archiveCache =
    CacheBuilder.newBuilder.maximumSize(preference(FileService.archiveCacheSize)).
      expireAfterAccess(preference(FileService.archiveCacheTime).millis, TimeUnit.MILLISECONDS).
      build[String, File]()

class FileService(implicit preference: Preference):

  private[fileservice] val deleteEmpty = ListBuffer[File]()

  def hashNoCache(file: File, hashType: HashType = HashType.default)(using TmpDirectory) =
    if file.isDirectory
    then hashDirectory(file, hashType)
    else Hash.file(file, hashType)

  def hash(file: File, hashType: HashType = HashType.default)(implicit newFile: TmpDirectory, fileServiceCache: FileServiceCache): Hash =
    fileServiceCache.hashCache.get((hashType, file.getCanonicalPath), hashNoCache(file, hashType))

  def hashDirectory(dir: File, hashType: HashType): Hash =
    val digest = Hash.digest(hashType)

    val stack = collection.mutable.Stack[(File, String)]()
    stack.push((dir, ""))

    while stack.nonEmpty
    do
      val (f, rel) = stack.pop()
      digest.update(rel.getBytes(java.nio.charset.StandardCharsets.UTF_8))

      val buffer = java.nio.ByteBuffer.allocate(4)
      buffer.putInt(f.mode)
      digest.update(buffer)

      if f.isDirectory
      then
        digest.update(Array[Byte]('d'))
        val children = f.listFiles.toSeq.sortBy(_.getName)
        children.reverse.foreach(c => stack.push((c, rel + "/" + c.getName)))
      else
        digest.update(Array[Byte]('f'))
        Hash.digestFile(f, digest)

    Hash.fromDigest(digest)

  def archiveForDir(directory: File)(implicit newFile: TmpDirectory, fileServiceCache: FileServiceCache): File =
    def archive =
      val ret = TmpDirectory.newFile("archive", ".tar")
      directory.archive(ret, time = false)
      wrapRemoveOnGC(ret)

    fileServiceCache.archiveCache.get(directory.getAbsolutePath, archive)

  private val emptyDeleter = new AsynchronousDeleter(WeakReference(this))
  private val gc = new FileServiceGC(WeakReference(this))

  def wrapRemoveOnGC(file: File): File = new FileService.FileWithGC(file.getPath, this)

  def deleteWhenEmpty(directory: File) =
    if (directory.exists() && !directory.delete()) deleteEmpty.synchronized { deleteEmpty += directory }

  def asynchronousRemove(file: File): Boolean = emptyDeleter.asynchronousRemove(file)



