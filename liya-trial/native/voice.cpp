#include "llama.h"
#include <jni.h>
#include <vector>
#include <string>
#include <mutex>
#include <atomic>
#include <algorithm>
static std::mutex lock;
static llama_model *model=nullptr;
static std::atomic<bool> stop{false};
extern "C" JNIEXPORT void JNICALL Java_com_vianerapps_trial_Brain_cancel(JNIEnv*,jclass){stop=true;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_vianerapps_trial_Brain_generate(JNIEnv *env,jclass,jstring path,jbyteArray prompt){
 std::lock_guard<std::mutex> guard(lock);
 stop=false;
 if(!model){
   static std::once_flag flag;
   std::call_once(flag,[]{llama_backend_init();});
   auto mp=llama_model_default_params();mp.n_gpu_layers=0;
   const char *file=env->GetStringUTFChars(path,nullptr);
   model=llama_model_load_from_file(file,mp);
   env->ReleaseStringUTFChars(path,file);
   if(!model)return nullptr;
 }
 const auto *v=llama_model_get_vocab(model);
 std::string data(env->GetArrayLength(prompt),0);
 env->GetByteArrayRegion(prompt,0,data.size(),(jbyte*)data.data());
 std::vector<llama_token> tokens(data.size()+16);
 int n=llama_tokenize(v,data.data(),data.size(),tokens.data(),tokens.size(),false,true);
 if(n<=0||stop)return nullptr;
 if(n>820){tokens.erase(tokens.begin()+64,tokens.begin()+64+n-820);n=820;}
 auto cp=llama_context_default_params();cp.n_ctx=1024;cp.n_batch=256;cp.n_threads=3;cp.n_threads_batch=3;
 auto *ctx=llama_init_from_model(model,cp);
 if(!ctx)return nullptr;
 auto *sampler=llama_sampler_chain_init(llama_sampler_chain_default_params());
 llama_sampler_chain_add(sampler,llama_sampler_init_top_k(32));
 llama_sampler_chain_add(sampler,llama_sampler_init_top_p(0.88f,1));
 llama_sampler_chain_add(sampler,llama_sampler_init_temp(0.56f));
 llama_sampler_chain_add(sampler,llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
 std::string result;
 for(int i=0;i<n&&!stop;i+=128){
   if(llama_decode(ctx,llama_batch_get_one(tokens.data()+i,std::min(128,n-i)))){stop=true;break;}
 }
 for(int i=0;i<128&&!stop;i++){
   auto id=llama_sampler_sample(sampler,ctx,-1);
   if(llama_vocab_is_eog(v,id))break;
   char buf[512];int m=llama_token_to_piece(v,id,buf,sizeof(buf),0,false);
   if(m>0)result.append(buf,m);
   if(i>60&&result.find_last_of(".!?")==result.size()-1)break;
   if(llama_decode(ctx,llama_batch_get_one(&id,1)))break;
 }
 llama_sampler_free(sampler);llama_free(ctx);
 if(stop||result.empty())return nullptr;
 auto out=env->NewByteArray(result.size());
 env->SetByteArrayRegion(out,0,result.size(),(jbyte*)result.data());
 return out;
}
