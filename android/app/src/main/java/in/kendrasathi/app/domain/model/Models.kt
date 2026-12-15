package `in`.kendrasathi.app.domain.model

import com.google.gson.JsonElement
import java.util.UUID

enum class Role { CLUSTER_HEAD, TEACHER, PRINCIPAL }
enum class QuestionType { SHORT_TEXT, LONG_TEXT, NUMBER, SINGLE_CHOICE, MULTIPLE_CHOICE, DROPDOWN, DATE, TIME, BOOLEAN }
data class Profile(val uid:String="",val fullName:String="",val email:String="",val photoUrl:String="",val phoneNumber:String="",val preferredLanguage:String="mr")
data class Membership(val userId:String="",val role:Role=Role.TEACHER,val clusterId:String="",val schoolId:String?=null,val status:String="",val fullName:String="",val schoolName:String="",val photoUrl:String="",val email:String="",val requestId:String="")
data class Cluster(val clusterId:String="",val clusterName:String="",val clusterCode:String="",val district:String="",val taluka:String="",val address:String="",val schoolCount:Int=0,val teacherCount:Int=0,val principalCount:Int=0,val pendingMemberCount:Int=0,val activeFormCount:Int=0,val submittedCount:Int=0,val pendingResponseCount:Int=0)
data class School(val schoolId:String="",val clusterId:String="",val schoolName:String="",val udiseCode:String="",val village:String="",val schoolType:String="PRIMARY",val address:String="",val contactNumber:String="",val principalName:String="",val district:String="",val taluka:String="",val status:String="ACTIVE",val teacherCount:Int=0,val principalCount:Int=0)
data class Me(val profile:Profile=Profile(),val membership:Membership?=null,val cluster:Cluster?=null,val school:School?=null)
data class Option(val id:String=UUID.randomUUID().toString(),val label:String="")
data class Question(val questionId:String=UUID.randomUUID().toString(),val title:String="",val type:QuestionType=QuestionType.SHORT_TEXT,val required:Boolean=true,val placeholder:String="",val options:List<Option> = emptyList(),val min:Double?=null,val max:Double?=null,val maxLength:Int=500)
data class Form(val formId:String="",val clusterId:String="",val title:String="",val description:String="",val shortDescription:String="",val status:String="DRAFT",val deadline:String?=null,val publishedAt:String?=null,val submittedAt:String?=null,val submittedByName:String?=null,val allSchools:Boolean=true,val schoolIds:List<String> = emptyList(),val questions:List<Question> = emptyList(),val schemaVersion:Int=1,val assignedSchoolCount:Int=0,val submittedSchoolCount:Int=0)
data class FormInput(val title:String="",val description:String="",val deadline:String?=null,val allSchools:Boolean=true,val schoolIds:List<String> = emptyList(),val questions:List<Question> = emptyList())
data class Submission(val schoolId:String="",val submittedByName:String="",val submittedByRole:String="",val submittedAt:String="",val answers:Map<String,JsonElement> = emptyMap())
data class Assignment(val schoolId:String="",val schoolNameSnapshot:String="",val udiseCodeSnapshot:String="",val status:String="PENDING",val submittedByName:String?=null,val submittedByRole:String?=null,val submittedAt:String?=null,val answers:Map<String,JsonElement>?=null)
data class AppNotification(val notificationId:String="",val type:String="",val messageArguments:Map<String,String> = emptyMap(),val relatedFormId:String?=null,val relatedSchoolId:String?=null,val isRead:Boolean=false,val createdAt:String="")
data class Page<T>(val items:List<T>,val nextCursor:String?=null)
data class NotificationLink(val formId:String?=null,val schoolId:String?=null,val type:String?=null)
